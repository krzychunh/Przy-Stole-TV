'use strict';

const effects = document.getElementById('stage-effects');
const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
const runningEffects = new Set();
const stageEase = 'cubic-bezier(.18,.72,.24,1)';
let stageNeedsSync = false;

function stopStageEffects() {
    for (const effect of runningEffects) effect.cancel();
    runningEffects.clear();
    effects.textContent = '';
}

function motionAllowed() {
    return !document.hidden && !reducedMotion.matches && typeof Element.prototype.animate === 'function';
}

function playEffect(element, frames, duration, delay=0, remove=false) {
    if (!element) return;
    const motion=element.animate(frames,{duration,delay,easing:stageEase,fill:'backwards'});
    runningEffects.add(motion);
    motion.onfinish=motion.oncancel=()=>{
        runningEffects.delete(motion);
        if (remove) element.remove();
    };
}

function cheer(element) {
    playEffect(element,[{transform:'scale(.88) rotate(-7deg)'},{transform:'scale(1.09) rotate(4deg)',offset:.55},
        {transform:'scale(1) rotate(0)'}],460);
}

function centerOf(element) {
    const box=element.getBoundingClientRect();
    return {x:box.left+box.width/2,y:box.top+box.height/2};
}

// Only an anonymous card back travels between a pile and a private hand.
function flyBack(source,destination,delay=0) {
    if (!source || !destination) return;
    const a=centerOf(source), b=centerOf(destination);
    const back=document.createElement('span');
    back.className='card back flying-back'; back.textContent='◇';
    effects.appendChild(back);
    back.style.left=(a.x-back.offsetWidth/2)+'px'; back.style.top=(a.y-back.offsetHeight/2)+'px';
    const x=b.x-a.x, y=b.y-a.y;
    playEffect(back,[{opacity:0,transform:'rotate(-14deg) scale(.6)'},
        {opacity:1,transform:`translate(${x*.38}px,${y*.38-13}px) rotate(-3deg) scale(.95)`,offset:.4},
        {opacity:0,transform:`translate(${x}px,${y}px) rotate(12deg) scale(.68)`}],440,delay,true);
}

function revealCard(card,origin,delay=0) {
    if (!card || !origin) return;
    const from=centerOf(origin), to=centerOf(card);
    playEffect(card,[{opacity:.15,transform:`translate(${from.x-to.x}px,${from.y-to.y}px) scale(.58) rotate(-13deg)`},
        {opacity:1,transform:'translate(0,-4px) scale(1.045) rotate(2deg)',offset:.78},
        {transform:'none'}],410,delay);
}

function celebrate() {
    const colors=['#68edd1','#ff8270','#ffd166','#b39aff'];
    for (let i=0;i<16;i++) {
        const bit=document.createElement('i');
        bit.className='confetti';
        bit.style.left=(i<8?4+i*4:96-(i-8)*4)+'%';
        bit.style.backgroundColor=colors[i%4];
        effects.appendChild(bit);
        const drift=(i<8?1:-1)*(26+i%4*14);
        playEffect(bit,[{opacity:0,transform:'translateY(0) rotate(0)'},
            {opacity:1,offset:.12},{opacity:0,transform:`translate(${drift}px,38vh) rotate(${110+i*23}deg)`}],
            850+(i%3)*110,(i%4)*46,true);
    }
}

function animatePodium() {
    if (!motionAllowed()) return;
    overlay.querySelectorAll('.podium-place').forEach((el,i)=>{
        playEffect(el,[{opacity:.4,transform:'translateY(1.1rem)'},{opacity:1,transform:'none'}],360,i*65);
    });
}

function animateStage(before,now) {
    stopStageEffects();
    if (!motionAllowed() || panel) return;
    if (now.phase==='lobby') {
        if (now.count>before.count) cheer(root.querySelector(`.seat[data-place="${now.count-1}"] .portrait`));
        if (host && before.mode!==now.mode) {
            cheer(root.querySelector('.mode.selected .tick'));
            playEffect(root.querySelector('.mode.selected .poster'),[{transform:'scale(1.055)'},{transform:'scale(1)'}],350);
        }
        return;
    }
    if (!now.game || now.self!==before.self) return;
    const g=now.game, old=before.game;
    const singleMove=now.v===before.v+1;
    const station=seat=>root.querySelector(`.tv-seat[data-seat="${seat}"] .tv-nameplate`);
    if (!old || before.round!==now.round) {
        if (now.round!==before.round+1 || (!singleMove && !['draw','auction','makaoTurn','canDraw'].includes(now.phase))) return;
        if (host) {
            const deck=root.querySelector('.tv-deck') || root.querySelector('.tv-core');
            playEffect(root.querySelector('.tv-light'),[{opacity:0},{opacity:.74,offset:.35},{opacity:0}],820);
            root.querySelectorAll('.tv-nameplate').forEach((seat,i)=>{
                flyBack(deck,seat,i*62);
                flyBack(deck,seat,now.count*62+i*62);
            });
        } else {
            root.querySelectorAll('.hand .card').forEach((el,i)=>playEffect(el,[
                {opacity:.25,transform:'translate(0,.65rem) rotate(-5deg)'},{opacity:1,transform:'none'}],240,i*20));
        }
        return;
    }
    if (before.mode!==now.mode || before.count!==now.count) return;
    const ends=(now.phase==='result' || now.phase==='over') && before.phase!==now.phase;
    if (ends) {
        celebrate();
        const points=root.querySelector('.tv-points') || root.querySelector('.score-head');
        playEffect(points,[{transform:'scale(.97)'},{transform:'none'}],420);
    }
    if (!host) {
        if (old.turn!==g.turn && !ends) cheer(root.querySelector('.notice-panel .portrait'));
        return;
    }
    const trickWon=now.mode==='tysiac' && !g.trick.length && g.tricks.some((n,i)=>n>old.tricks[i]);
    if (!trickWon && old.turn!==g.turn && g.turn>=0) cheer(station(g.turn).querySelector('.portrait'));
    if (now.mode==='remik') {
        if (singleMove && before.phase==='draw' && now.phase==='lay') {
            flyBack(root.querySelector(old.discard===g.discard?'.tv-stock':'.tv-discard'),station(old.turn));
        } else if (old.discard!==g.discard) {
            // After a fast draw and discard the next player is already at the stock.
            const discarder=now.phase==='draw'?(g.turn+now.count-1)%now.count:singleMove?old.turn:-1;
            if (discarder>=0) revealCard(root.querySelector('.tv-discard .tv-face'),station(discarder));
        }
        const known=new Set();
        old.melds.forEach(m=>m.cards.forEach(id=>known.add(id)));
        const newSources=new Map();
        g.melds.forEach(m=>m.cards.forEach((id,i)=>{
            if (!known.has(id)) newSources.set(id,m.by[i]>=0?m.by[i]:m.owner);
        }));
        let next=0;
        root.querySelectorAll('.tv-meld .tv-face').forEach(el=>{
            const seat=newSources.get(Number(el.dataset.card));
            if (seat>=0) revealCard(el,station(seat),(next++%10)*24);
        });
    } else if (now.mode==='makao' || now.mode==='kanasta') {
        animateExtra(before,now,station,singleMove);
    } else if (g.trick.length || trickWon) {
        // The layout already maps each public card to the person who played it.
        const known=new Set(old.trick.concat(old.last));
        root.querySelectorAll('.tv-trick-card .tv-face').forEach(el=>{
            if (!known.has(Number(el.dataset.card))) revealCard(el,el.closest('.tv-seat').querySelector('.tv-nameplate'));
        });
        if (trickWon) {
            const winner=station(g.lastWinner);
            cheer(winner.querySelector('.portrait'));
            root.querySelectorAll('.tv-trick-card').forEach((card,i)=>flyBack(card,winner,260+i*35));
        }
    }
}

document.addEventListener('visibilitychange',()=>{
    if (document.hidden) { stageNeedsSync=true; stopStageEffects(); }
});
const motionPreferenceChanged=()=>{if(reducedMotion.matches) stopStageEffects();};
if (reducedMotion.addEventListener) reducedMotion.addEventListener('change',motionPreferenceChanged);
else if (reducedMotion.addListener) reducedMotion.addListener(motionPreferenceChanged);
