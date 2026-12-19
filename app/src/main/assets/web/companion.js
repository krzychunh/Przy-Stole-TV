'use strict';

// The TV keeps a single canvas when the table or the guide panel is repainted.
(function () {
    const sides=['south','west','north','east'];
    const yaw=[-.30,-.52,-.32,-.13], pitch=[.12,0,-.12,.025];
    const motion=window.matchMedia('(prefers-reduced-motion: reduce)');
    const canvas=document.createElement('canvas'), sprite=document.createElement('canvas');
    canvas.setAttribute('aria-hidden','true');sprite.setAttribute('aria-hidden','true');
    const fallbackImage=new Image();
    let slot=null, suit=0, side=0, lastGame='', lastTurn=-1, wasEnd=false;
    let speaking=false, expression='', since=0, drawing=0, lastFrame=-100, angle=yaw[0], tilt=pitch[0];
    let aimYaw=yaw[0],aimPitch=pitch[0];
    let webgl=null, renderer=null, model=null, loading=false, requestedGL=false, lost=false, nextRetry=0;
    let reduced=motion.matches;

    function transform(pos,rx=0,ry=0,rz=0,sx=1,sy=1,sz=1) {
        const a=Math.cos(rx),b=Math.sin(rx),c=Math.cos(ry),d=Math.sin(ry),e=Math.cos(rz),f=Math.sin(rz);
        return new Float32Array([(c*e+d*b*f)*sx,a*f*sx,(-d*e+c*b*f)*sx,0,
            (-c*f+d*b*e)*sy,a*e*sy,(d*f+c*b*e)*sy,0,d*a*sz,-b*sz,c*a*sz,0,pos[0],pos[1],pos[2],1]);
    }
    function multiply(a,b) {
        const product=new Float32Array(16);
        for(let col=0;col<4;col++)for(let row=0;row<4;row++)
            product[col*4+row]=a[row]*b[col*4]+a[4+row]*b[col*4+1]+a[8+row]*b[col*4+2]+a[12+row]*b[col*4+3];
        return product;
    }
    const identity=transform([0,0,0]);
    const vert='attribute vec3 aPos,aNormal; uniform mat4 model; uniform vec2 focus; varying vec3 normal,position; void main(){'+
        'vec3 p=(model*vec4(aPos,1.)).xyz;position=p;vec3 x=model[0].xyz,y=model[1].xyz,z=model[2].xyz;'+
        'normal=x*aNormal.x/dot(x,x)+y*aNormal.y/dot(y,y)+z*aNormal.z/dot(z,z);'+
        'float depth=6.-p.z;gl_Position=vec4(p.x*focus.x,(p.y-1.43)*focus.y,depth*1.03-1.,depth);}';
    const frag='precision mediump float; uniform vec3 pigment; uniform vec2 finish; varying vec3 normal,position; void main(){'+
        'vec3 n=normalize(normal),v=normalize(vec3(0.,1.43,6.)-position),l=normalize(vec3(-.66,.86,1.16));'+
        'float diff=max(dot(n,l)*.82+.18,0.),fill=max(dot(n,normalize(vec3(.8,.19,.4))),0.);'+
        'float rim=pow(1.-max(0.,dot(n,v)),2.4),spec=pow(max(0.,dot(n,normalize(l+v))),mix(19.,82.,1.-finish.y));'+
        'vec3 col=pigment*(vec3(.37,.40,.48)+vec3(.88,.81,.70)*diff+.26*fill)'+
        '+vec3(1.,.85,.64)*spec*(.07+.35*finish.x)+(.025+pigment*.14)*rim;'+
        'gl_FragColor=vec4(pow(clamp(col,0.,1.),vec3(.4545)),1.);}';
    function shader(gl,type,source) {
        const item=gl.createShader(type);gl.shaderSource(item,source);gl.compileShader(item);
        if(!gl.getShaderParameter(item,gl.COMPILE_STATUS))throw new Error(gl.getShaderInfoLog(item));
        return item;
    }
    function unpack(bytes) {
        const v=new DataView(bytes);
        if(v.getUint32(0,true)!==0x46546c67 || v.getUint32(4,true)!==2)throw new Error('Model GLB');
        const jsonSize=v.getUint32(12,true);
        const doc=JSON.parse(new TextDecoder().decode(new Uint8Array(bytes,20,jsonSize)));
        return {doc,bytes:new Uint8Array(bytes,28+jsonSize)};
    }
    function createRenderer(gl,asset) {
        const doc=asset.doc,program=gl.createProgram();
        const vs=shader(gl,gl.VERTEX_SHADER,vert),fs=shader(gl,gl.FRAGMENT_SHADER,frag);
        gl.attachShader(program,vs);gl.attachShader(program,fs);gl.linkProgram(program);
        gl.deleteShader(vs);gl.deleteShader(fs);
        if(!gl.getProgramParameter(program,gl.LINK_STATUS))throw new Error(gl.getProgramInfoLog(program));
        gl.useProgram(program);
        const pos=gl.getAttribLocation(program,'aPos'),normal=gl.getAttribLocation(program,'aNormal');
        const uModel=gl.getUniformLocation(program,'model'),uFocus=gl.getUniformLocation(program,'focus');
        const pigment=gl.getUniformLocation(program,'pigment'),finish=gl.getUniformLocation(program,'finish');
        function buffer(type) {
            const b=gl.createBuffer();gl.bindBuffer(type,b);gl.bufferData(type,asset.bytes,gl.STATIC_DRAW);return b;
        }
        buffer(gl.ARRAY_BUFFER);buffer(gl.ELEMENT_ARRAY_BUFFER);
        gl.enableVertexAttribArray(pos);gl.enableVertexAttribArray(normal);
        gl.enable(gl.DEPTH_TEST);gl.disable(gl.CULL_FACE);gl.clearColor(0,0,0,0);
        const access=doc.accessors.map(a=>Object.assign({},a,{offset:(a.byteOffset||0)+(doc.bufferViews[a.bufferView].byteOffset||0)}));
        const batches=doc.meshes.map(m=>m.primitives.map(p=>({p:access[p.attributes.POSITION],n:access[p.attributes.NORMAL],
            index:access[p.indices],mat:doc.materials[p.material].pbrMetallicRoughness})));
        function node(i,parent,pose) {
            const n=doc.nodes[i],t=n.translation.slice();let local;
            switch(n.name) {
            case 'Body':t[1]+=pose.bob;local=transform(t,0,pose.yaw*.21,pose.lean);break;
            case 'Head':local=transform(t,pose.pitch,pose.yaw,pose.lean*.6);break;
            case 'EyeL':case 'EyeR':local=transform(t,0,0,0,1,pose.eye,1);break;
            case 'Mouth':local=transform(t,0,0,0,1,pose.mouth,1);break;
            case 'ArmL':local=transform(t,pose.armX,0,pose.armL);break;
            case 'ArmR':local=transform(t,-pose.armX*.6,0,pose.armR);break;
            default:local=transform(t);
            }
            const world=multiply(parent,local);
            gl.uniformMatrix4fv(uModel,false,world);
            for(const b of batches[n.mesh]) {
                const c=b.mat.baseColorFactor;
                gl.uniform3f(pigment,c[0],c[1],c[2]);gl.uniform2f(finish,b.mat.metallicFactor,b.mat.roughnessFactor);
                gl.vertexAttribPointer(pos,3,gl.FLOAT,false,0,b.p.offset);gl.vertexAttribPointer(normal,3,gl.FLOAT,false,0,b.n.offset);
                gl.drawElements(gl.TRIANGLES,b.index.count,b.index.componentType,b.index.offset);
            }
            if(n.children)for(const child of n.children)node(child,world,pose);
        }
        return function draw(width,height,variant,pose) {
            gl.viewport(0,0,width,height);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
            const aspect=width/height,f=Math.min(3.85,aspect*6.28);
            gl.uniform2f(uFocus,f/aspect,f);
            for(const root of doc.scenes[variant].nodes)node(root,identity,pose);
        };
    }
    function basePose(direction) {
        return {yaw:yaw[direction],pitch:pitch[direction],eye:1,mouth:.75,bob:0,lean:0,armX:0,armL:-.04,armR:.06};
    }
    function poseAt(now) {
        const p=basePose(side),sec=now/1000,age=(now-since)/1000;
        p.yaw=aimYaw;p.pitch=aimPitch;
        if(!reduced) {
            angle+=(p.yaw-angle)*.18;tilt+=(p.pitch-tilt)*.18;
            p.yaw=angle+.035*Math.sin(sec*.82);p.pitch=tilt+.026*Math.sin(sec*1.36);
            p.bob=.020*Math.sin(sec*1.85);p.lean=.017*Math.cos(sec*1.21);
            const blink=(sec+.31*suit)%4.4;
            p.eye=blink<.20?Math.max(.085,Math.abs(blink-.1)*10):1;
            p.mouth=speaking?1.06+.47*Math.sin(sec*16)+.14*Math.sin(sec*28):.75;
            if(expression==='welcome' && age<1.6){
                const beat=Math.sin(Math.PI*age/1.6);p.armR+=beat*(1.16+.30*Math.sin(age*15));p.lean-=beat*.06;
            }else if(expression==='turn' && age<1.0){
                const beat=Math.sin(Math.PI*age);p.armL-=beat*.46;p.armX=beat*-.18;
            }else if(expression==='win' && age<2.8){
                const beat=Math.min(1,age*4,(2.8-age)*3);p.armR+=1.00*beat;p.armL-=.63*beat;
                p.bob+=.075*beat*Math.abs(Math.sin(age*6));p.mouth=Math.max(1.05,p.mouth);
            }
        }
        return p;
    }
    // Same 3D model in baked poses on devices whose WebView cannot create a WebGL context.
    function fallbackFrame(now,p) {
        if(!reduced && !speaking) {
            const age=(now-since)/1000;
            if(expression==='win' && age<2.8)return 16+(Math.floor(age*5)%2);
            if(expression==='welcome' && age<1.6)return 18+(Math.floor(age*5)%2);
        }
        return side*4+(speaking && !reduced?(p.mouth>1.16?3:2):p.eye<.56?1:0);
    }
    function drawSprite(width,height,now,p) {
        if(!fallbackImage.naturalWidth)return;
        const ctx=sprite.getContext('2d');if(!ctx)return;
        const fw=fallbackImage.naturalWidth/20,fh=fallbackImage.naturalHeight/4;
        const scale=Math.min(width/fw,height/fh);ctx.clearRect(0,0,width,height);
        ctx.drawImage(fallbackImage,fw*fallbackFrame(now,p),fh*suit,fw,fh,(width-fw*scale)/2,
            (height-fh*scale)/2-p.bob*height*.22,fw*scale,fh*scale);
    }
    function activate() {
        if(!slot)return;
        if(!fallbackImage.src)fallbackImage.src='/prowadzacy.webp';
        if(!requestedGL) {
            requestedGL=true;
            try {webgl=canvas.getContext('webgl',{alpha:true,antialias:true,depth:true,powerPreference:'low-power'});} catch (_) {}
        }
        if(webgl && !lost && !renderer && !loading && performance.now()>=nextRetry) {
            loading=true;
            const source=model?Promise.resolve(model):fetch('/prowadzacy.glb').then(r=>{
                if(!r.ok)throw new Error('Model GLB');return r.arrayBuffer();
            }).then(unpack);
            source.then(value=>{model=value;if(!lost)renderer=createRenderer(webgl,model);})
                .catch(()=>{nextRetry=performance.now()+8000;})
                .then(()=>{loading=false;mount();});
        }
    }
    function mount() {
        if(!slot)return;
        const view=renderer?canvas:sprite;
        if(view.parentNode!==slot){slot.textContent='';slot.appendChild(view);}
        view.dataset.renderer=renderer?'webgl':'sprite';wake();
    }
    function wake() {
        if(slot && !document.hidden && !drawing)drawing=requestAnimationFrame(frame);
    }
    function frame(now) {
        drawing=0;if(!slot || document.hidden)return;
        const limit=renderer?30:16;
        if(now-lastFrame>=1000/limit || reduced) {
            const el=renderer?canvas:sprite,box=slot.getBoundingClientRect();
            const dpr=Math.min(window.devicePixelRatio||1,1.65,520/Math.max(1,box.height));
            const width=Math.max(1,Math.round(box.width*dpr)),height=Math.max(1,Math.round(box.height*dpr));
            if(el.width!==width || el.height!==height){el.width=width;el.height=height;}
            const pose=poseAt(now);
            if(renderer)renderer(width,height,suit,pose);else drawSprite(width,height,now,pose);
            lastFrame=now;
        }
        if(!reduced)wake();
    }
    function sync(where,variant,table) {
        slot=where;
        if(!slot) {
            cancelAnimationFrame(drawing);drawing=0;
            if(canvas.parentNode)canvas.remove();if(sprite.parentNode)sprite.remove();
            return;
        }
        const now=performance.now(),g=table.game,key=table.mode+'|'+table.round+'|'+(g?'deal':'lobby');
        const end=table.phase==='result'||table.phase==='over',turn=g?g.turn:-1;
        if(key!==lastGame || suit!==variant){expression='welcome';since=now;}
        else if(end && !wasEnd){expression='win';since=now;}
        else if(turn>=0 && lastTurn!==turn){expression='turn';since=now;}
        lastGame=key;lastTurn=turn;wasEnd=end;suit=variant;
        side=turn<0?0:Math.max(0,sides.indexOf(tvPlaces[table.count][turn]));
        aimYaw=0;aimPitch=0;
        const seat=turn>=0 && root.contains(slot) && root.querySelector('.tv-seat[data-seat="'+turn+'"] .tv-nameplate');
        if(seat) {
            const target=seat.getBoundingClientRect(),hostBox=slot.getBoundingClientRect(),felt=root.querySelector('.tv-felt').getBoundingClientRect();
            const dx=(target.left+target.width/2)-(hostBox.left+hostBox.width/2);
            const dy=(target.top+target.height/2)-(hostBox.top+hostBox.height*.36);
            aimYaw=Math.max(-.54,Math.min(.54,.65*dx/Math.max(1,felt.width)));
            aimPitch=Math.max(-.17,Math.min(.17,.55*dy/Math.max(1,felt.height)));
        }
        activate();lastFrame=-100;mount();
    }
    canvas.addEventListener('webglcontextlost',event=>{event.preventDefault();lost=true;renderer=null;mount();});
    canvas.addEventListener('webglcontextrestored',()=>{lost=false;nextRetry=0;activate();});
    fallbackImage.onload=()=>{lastFrame=-100;wake();};
    function onMotion(){reduced=motion.matches;lastFrame=-100;wake();}
    if(motion.addEventListener)motion.addEventListener('change',onMotion);else motion.addListener(onMotion);
    window.addEventListener('resize',()=>{lastFrame=-100;wake();});
    function currentVoice() {
        if(window.PrzyStoleVoice && typeof window.PrzyStoleVoice.speaking==='function')
            speaking=Boolean(window.PrzyStoleVoice.speaking());
    }
    document.addEventListener('visibilitychange',()=>{
        if(document.hidden){cancelAnimationFrame(drawing);drawing=0;}else{currentVoice();lastFrame=-100;wake();}
    });
    window.onCompanionVoice=value=>{speaking=Boolean(value);wake();};
    window.tableCompanion={sync};
    currentVoice();
    if(typeof syncCompanion==='function')syncCompanion();
})();
