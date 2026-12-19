
'use strict';
const root = document.getElementById('root'), overlay = document.getElementById('overlay'), notice = document.getElementById('notice');
const host = location.pathname === '/tv';
document.body.className = host ? 'host' : 'mobile';
if (host) document.documentElement.classList.add('host-root');
function readStore(store,key) { try { return window[store].getItem(key) || ''; } catch (_) { return ''; } }
function writeStore(store,key,value) { try { window[store].setItem(key,value); } catch (_) {} }
function ticketKey() {
    const bytes = new Uint8Array(16); crypto.getRandomValues(bytes);
    return Array.from(bytes, n => ('0' + n.toString(16)).slice(-2)).join('');
}
let key = '', ticket = '', initialPin = new URLSearchParams(location.search).get('p') || '';
if (host) {
    loadGuide();
    const companionScript=document.createElement('script');
    companionScript.src='/companion.js';document.head.appendChild(companionScript);
    key = location.hash.slice(1) || readStore('sessionStorage','stol-host');
    writeStore('sessionStorage','stol-host',key);
    if (location.hash) history.replaceState(null,'','/tv');
} else {
    ticket = readStore('localStorage','stol-seat') || ticketKey();
    writeStore('localStorage','stol-seat',ticket);
}
let state = null, selected = [], staged = [], sorting = 'suit', panel = '', panelTrigger = '';
let busy = false, getting = false, offline = false, noticeTimer = 0, focusPending = '';
let drawEndsAt = 0;
const drawDuration = 5000;
const symbols = ['♠︎','♥︎','♦︎','♣︎'], suits = ['pik','kier','karo','trefl'];
const modes = { remik:'Remik', tysiac:'Tysiąc', makao:'Makao', kanasta:'Kanasta' };
const captions = {remik:'2–4 graczy · 5 rozdań',tysiac:'3 graczy · do 1000 pkt',makao:'2–4 graczy · 3 wygrane',kanasta:'2–4 graczy · do 5000 pkt'};
const phaseNames = { makaoTurn:'Zagranie lub dobranie',canDraw:'Dobieranie',canLay:'Wykładanie',auction:'Licytacja', give:'Rozdanie musiku', contract:'Deklaracja', trick:'Rozgrywka', draw:'Dobieranie', lay:'Wykładanie', result:'Wyniki rozdania', over:'Koniec meczu' };
const esc = value => String(value == null ? '' : value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
function btn(action, label, cls='minor', val='', disabled=false) {
    return `<button type="button" class="${cls}" data-act="${action}" data-val="${esc(val)}" ${disabled?'disabled':''}>${label}</button>`;
}
function identity(el) { return el && el.dataset && el.dataset.act ? el.dataset.act+'|'+(el.dataset.val||'') : ''; }
function focusBy(scope,id) {
    if (!id) return false;
    const el = Array.from(scope.querySelectorAll('button:not(:disabled),[tabindex="0"]')).find(e => identity(e)===id);
    if (!el) return false;
    try { el.focus({preventScroll:true}); } catch (_) { el.focus(); } return true;
}
function say(message) {
    notice.textContent=message; clearTimeout(noticeTimer);
    noticeTimer=setTimeout(()=>{notice.textContent='';},4400);
}
function rank(id) { return id % 13 + 1; }
function suit(id) { return Math.floor(id/13)%4; }
function rankText(r) { return ({1:'A',11:'J',12:'Q',13:'K'})[r] || String(r); }
function isJoker(id) { return id >= 104 && state.mode!=='makao'; }
function cardName(id) { return isJoker(id) ? 'Joker' : rankText(rank(id))+' '+suits[suit(id)]; }
function card(id, opts={}) {
    if (id === undefined || id < 0) return '<span class="card back">◇</span>';
    const joker = isJoker(id), resolved = opts.as, red = !joker && (suit(id)===1 || suit(id)===2);
    const cls = 'card'+(red?' red':'')+(joker?' joker':'')+(opts.chosen?' chosen':'')+(opts.staged?' staged':'')+(opts.drawn?' just-drawn':'');
    const label = cardName(id)+(joker && resolved != null?' jako '+cardName(resolved):'');
    const inner = joker ? `<b>★</b><span class="sub">${resolved==null?'Joker':rankText(rank(resolved))+symbols[suit(resolved)]}</span>` :
        `<b>${rankText(rank(id))}</b><span class="suit">${symbols[suit(id)]}</span>`;
    const tag=opts.order?`<span class="token">${opts.order}</span>`:'';
    if (opts.click) return `<button type="button" class="${cls}" data-act="card" data-val="${id}" aria-label="${esc(label)}" aria-pressed="${!!opts.chosen}" ${opts.disabled?'disabled':''}>${inner}${tag}</button>`;
    return `<span class="${cls}" aria-label="${esc(label)}" title="${esc(label)}">${inner}</span>`;
}
const portrait = '<span class="portrait" aria-hidden="true"></span>';
function mark() { return '<div class="bar-left"><span class="mark" aria-hidden="true">♠︎</span><span class="brand">Przy Stole</span></div>'; }
function bar(join=false) {
    return `<header class="bar">${mark()}<div class="bar-actions">${offline?'<span class="net">Łączenie…</span>':''}${host?guideButton():''}${btn('rules','Zasady')}${!join?btn('scores','Wyniki'):''}${host?btn('manage','Stół'):''}</div></header>`;
}
function modeButton(m) {
    const active=state.mode===m;
    return `<button type="button" class="mode${active?' selected':''}" data-act="mode" data-val="${m}" aria-pressed="${active}">
      <img class="poster" src="/${m}.webp" alt=""><span class="mode-body"><span><span class="game-title">${modes[m]}</span>
      <span class="game-sub">${captions[m]}</span></span><span class="tick" aria-hidden="true">${active?'✓':''}</span></span></button>`;
}
function seats(withPlaceholders) {
    const list=state.names.map((n,i)=>{
        const bot=state.bots[i];
        if(host && withPlaceholders && bot)
            return `<button type="button" class="seat bot-seat tone-${i}" data-place="${i}" data-act="remove" data-val="${i}" aria-label="Usuń ze stołu: ${esc(n)}">${portrait}${esc(n)} <span aria-hidden="true">×</span></button>`;
        return `<span class="seat tone-${i}${bot?' bot-seat':''}" data-place="${i}">${portrait}${esc(n)}${i===state.self?' (Ty)':''}</span>`;
    });
    if (withPlaceholders) for (let i=list.length;i<state.max;i++) list.push('<span class="seat empty">Wolne miejsce</span>');
    return `<div class="seat-list">${list.join('')}</div>`;
}
function qrTicket() {
    if (!state.url) return `<aside class="ticket"><div class="ticket-top"><h2>Połącz telewizor</h2><p>Podłącz TV do domowego Wi-Fi lub routera przez Ethernet. Tutaj pojawi się kod QR.</p></div></aside>`;
    return `<aside class="ticket"><div class="ticket-top"><h2>Dołącz telefonem</h2><p>Zeskanuj kod aparatem.<br>Użyj tej samej sieci co TV.</p><canvas id="qr" aria-label="Kod QR z adresem i kodem stołu"></canvas></div><div class="ticket-details"><p>Lub wpisz w przeglądarce</p><strong class="address">${esc(state.url.replace(/^http:\/\//,'').replace(/\/$/,''))}</strong><span class="pin">Kod stołu <strong>${esc(state.pin)}</strong></span></div></aside>`;
}
function paintQR(id='qr') {
    const canvas=document.getElementById(id); if (!canvas || !state.url) return;
    const qr=new TableQR(-1,0); qr.addData(state.url+'?p='+state.pin); qr.make();
    const n=qr.getModuleCount(), unit=8;
    canvas.width=canvas.height=(n+8)*unit; const ctx=canvas.getContext('2d');
    ctx.fillStyle='#fff'; ctx.fillRect(0,0,canvas.width,canvas.height); ctx.fillStyle='#14172d';
    for(let y=0;y<n;y++) for(let x=0;x<n;x++) if(qr.isDark(y,x)) ctx.fillRect((x+4)*unit,(y+4)*unit,unit,unit);
}
function hostLobby() {
    const missing=Math.max(0,state.min-state.count);
    const start=(!state.humans || missing===0) ? btn('start','Rozdaj karty','primary','',!state.humans) :
        btn('startWithBots',missing===1?'Graj z botem':`Graj z ${missing} botami`,'primary','',!state.humans);
    const prompt=state.humans?'':'<span class="help">Czekamy na pierwszy telefon.</span>';
    return `<div class="layout"><div><div class="headline"><h1>Wybierz grę</h1></div><div class="modes">${Object.keys(modes).map(modeButton).join('')}</div><section class="seats-box"><div class="seat-head"><h2>Przy stole</h2><span class="muted">${state.count} / ${state.max}</span></div>${seats(true)}<div class="start-row">${start}${btn('addBot','Dodaj bota','option','',!state.canAddBot)}${prompt}</div></section></div>${qrTicket()}</div>`;
}
function standings(totals,mode,priority) {
    const seats=totals.map((_,i)=>i).sort((a,b)=>Number(b===priority)-Number(a===priority) ||
        (mode==='remik'?totals[a]-totals[b]:totals[b]-totals[a]) || a-b);
    let place=0;
    return seats.map((seat,index)=>{
        if(index===0 || seats[index-1]===priority || totals[seat]!==totals[seats[index-1]]) place=index+1;
        return {seat,place};
    });
}
function scoreboard(names,totals,mode,priority) {
    if (!names || !names.length) return '<p class="help">Gracze pojawią się po dołączeniu do stołu.</p>';
    const rows=scorePlaces(names,totals,mode,priority).map(({seat,place,name})=>
        `<tr class="${place===1?'leader':''}"><td class="name">${esc(name)}</td><td>${place}.</td><td>${totals[seat]}</td></tr>`);
    return `<div class="table-wrap"><table><thead><tr><th>Gracz</th><th>Miejsce</th><th>${mode==='remik'?'Punkty karne':'Punkty'}</th></tr></thead><tbody>${rows.join('')}</tbody></table></div>`;
}
function roundTable(names, rows) {
    if (!rows.length) return '<p class="help">Pierwszy wynik pojawi się po zakończeniu rozdania.</p>';
    return `<div class="table-wrap"><table><thead><tr><th>Rozd.</th>${names.map(n=>`<th>${esc(n)}</th>`).join('')}</tr></thead><tbody>${rows.map((r,i)=>`<tr><td>${i+1}.</td>${r.map(v=>`<td>${v}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;
}
function resultPanel() {return `<section class="panel"><div class="score-head"><h2>Tabela wyników</h2></div>${scoreboard(state.names,state.totals,state.mode,state.priorityWinner)}<p class="help">${state.mode==='remik'?'Wygrywa najmniej punktów karnych.':state.mode==='kanasta'?'Cel meczu to 5000 punktów.':state.mode==='makao'?'Wygrywa pierwszy gracz, który wygra 3 rozdania.':'Cel meczu to 1000 punktów.'}</p></section>`;}
function trickSet(cards,lead) {
    return cards.length?`<div class="trick-line">${cards.map((c,i)=>`<span class="trick-slot">${card(c)}<small>${esc(state.names[(lead+i)%3])}</small></span>`).join('')}</div>`:'<p class="help">Pierwsza karta rozpocznie lewę.</p>';
}
function groupList(interactive) {
    const g=state.game;
    if(!g.melds.length) return '<p class="help">Wyłożone karty pojawią się tutaj.</p>';
    return g.melds.map((m,i)=>{
        let buttons='';
        if(interactive && g.opened && state.phase==='lay' && g.turn===state.self)
            buttons=`<div class="actions">${btn('attach','Dołóż','minor',i,!selected.length || !!staged.length)}${m.cards.some(c=>c>=104) && g.swapped<0?btn('swap','Podmień jokera','minor',i,selected.length!==1||!!staged.length):''}</div>`;
        return `<div class="group"><div class="cards">${m.cards.map((c,k)=>card(c,{as:m.as[k]})).join('')}</div>${buttons}</div>`;
    }).join('');
}
function publicBoard(interactive=false) {
    const g=state.game;
    if (state.mode==='remik') return `<section class="board"><h2>Na stole</h2><div class="line"><span class="label">Odrzut</span>${g.discard>=0?card(g.discard):'<span class="help">Pusto</span>'}<span class="help">W stosie: ${g.stock}</span></div><div class="board-line"><p class="label">Wyłożone układy</p>${groupList(interactive)}</div></section>`;
    if(state.mode==='makao' || state.mode==='kanasta') return extraBoard();
    let detail='';
    if(g.kitty) detail=`<div class="board-line"><p class="label">Odkryty musik</p><div class="cards">${g.kitty.map(id=>card(id)).join('')}</div></div>`;
    if(state.phase==='trick' || state.phase==='result' || state.phase==='over') {
        detail=`<div class="board-line"><p class="label">${g.trick.length?'Bieżąca lewa':g.last.length?'Ostatnia lewa · '+esc(state.names[g.lastWinner]):'Pierwsza lewa'}</p>${g.trick.length?trickSet(g.trick,g.opening):trickSet(g.last,g.lastLead)}</div>`;
    }
    return `<section class="board"><h2>${state.phase==='auction'?'Licytacja':'Na stole'}</h2><p class="play-title">${esc(state.names[g.declarer])} · ${g.bid} pkt</p><p class="help">Atut: ${g.trump<0?'jeszcze nieustalony':symbols[g.trump]+' '+suits[g.trump]}</p>${detail}<p class="status-note">${esc(g.note)}</p></section>`;
}
function gameHeading() {
    return `<div class="headline"><h1>${modes[state.mode]}</h1><span class="round">Rozdanie ${state.round}${state.mode==='remik'?' / 5':''}</span></div>`;
}
let draftName=host?'':readStore('localStorage','stol-name'), draftPin=/^[0-9]{4}$/.test(initialPin)?initialPin:'';
function joinPhone() {
    return `${bar(true)}<div class="phone-poster"><img src="/${state.mode}.webp" alt=""><h1>${modes[state.mode]}</h1></div><section class="join-panel"><h2>Dołącz do stołu</h2><p class="help">Twoje karty będą widoczne na tym telefonie.</p><form id="join-form"><label for="name">Jak masz na imię?</label><input id="name" name="name" autocomplete="nickname" autocapitalize="words" maxlength="24" placeholder="Imię lub nick" value="${esc(draftName)}" required><label for="pin">Kod z telewizora</label><input id="pin" inputmode="numeric" name="pin" autocomplete="off" maxlength="4" pattern="[0-9]{4}" value="${esc(draftPin)}" placeholder="4 cyfry" required><button type="submit" class="primary">Zajmij miejsce</button></form></section>`;
}
function mobileLobby() {
    return `${bar()}<p class="kicker">Poczekalnia</p><h1>${modes[state.mode]}</h1><section class="join-panel"><div class="phone-seat tone-${state.self}">${portrait}<div><small>Miejsce ${state.self+1}</small><h2>${esc(state.names[state.self])}, masz miejsce</h2></div></div><p class="help">Gdy gospodarz rozda karty na telewizorze, Twoja ręka pojawi się tutaj.</p><div class="gap">${seats(false)}</div><div class="actions gap">${btn('leave','Opuść stół')}</div></section>`;
}
function handView() {
    const g=state.game, mine=g.turn===state.self, choose=mine && ['give','trick','lay','makaoTurn','canLay'].includes(state.phase) || mine && state.phase==='canDraw' && Array.isArray(g.proof);
    const list=g.hand.slice();
    list.sort((a,b)=>{
        if(isJoker(a)||isJoker(b)) return a-b;
        return sorting==='rank' ? rank(a)-rank(b)||suit(a)-suit(b)||a-b : suit(a)-suit(b)||rank(a)-rank(b)||a-b;
    });
    const queued=state.mode==='kanasta' ? canReserved() : [].concat(...staged);
    const drawn=g.recentDraw && drawEndsAt>performance.now()?(g.recentDraw.cards || [g.recentDraw.card]):[];
    const disabled=id=>queued.includes(id) || mine && (state.phase==='trick' && !g.legal.includes(id) ||
        state.phase==='makaoTurn' && !canSelectMakao(id));
    return `<section class="panel handpanel"><div class="split"><h2>Twoja ręka</h2>${btn('sort',sorting==='suit'?'Sortuj: kolor':'Sortuj: wartość')}</div><div class="hand">${list.map(id=>card(id,{click:choose,drawn:drawn.includes(id),chosen:selected.includes(id),staged:queued.includes(id),disabled:disabled(id),order:(state.phase==='give'||state.phase==='makaoTurn'&&selected.length>1)&&selected.includes(id)?selected.indexOf(id)+1:0})).join('')}</div>${choose?choiceControls():''}</section>`;
}
function bidControl() {
    const g=state.game, auction=state.phase==='auction', low=auction?g.bid+10:g.bid;
    const options=[];
    for (let v=low;v<=g.limit;v+=10) options.push(`<option value="${v}">${v} pkt</option>`);
    return `<div class="actions">${options.length?`<select id="amount" aria-label="Liczba punktów">${options.join('')}</select>${btn(auction?'bid':'declare',auction?'Licytuj':'Zatwierdź kontrakt','primary')}`:''}${auction?btn('pass','Pasuję'):''}</div>`;
}
function choiceControls() {
    const g=state.game, s=state.self;
    if(state.mode==='makao' || state.mode==='kanasta') return extraChoices();
    if(state.phase==='give') {
        return `<p class="help">Wybierz dwie karty w kolejności przekazania.</p><p class="help">1. ${esc(state.names[(s+1)%3])} · 2. ${esc(state.names[(s+2)%3])}</p><div class="actions">${btn('give','Przekaż karty','primary','',selected.length!==2)}</div>`;
    }
    if(state.phase==='trick') {
        const can=selected.length===1 && g.marriage.includes(selected[0]);
        return `<div class="actions">${btn('play','Zagraj kartę','primary','',selected.length!==1)}${can?btn('marry','Zagraj z meldunkiem'):''}</div>`;
    }
    const hasPlan=staged.length>0;
    const plan=hasPlan?`<div class="board-line"><p class="label">Przygotowane układy</p>${staged.map((list,i)=>`<div class="group"><div class="cards">${list.map(id=>card(id)).join('')}</div>${btn('unstage','Usuń','minor',i)}</div>`).join('')}</div>`:'';
    return `${!g.opened?'<p class="help">Otwarcie: minimum 51 pkt i czysty sekwens. Przy kilku układach użyj „Odłóż układ”, a potem zatwierdź całość.</p>':''}${g.swapped>=0?'<p class="help">Podmieniony joker musi wrócić na stół w tej turze.</p>':''}${plan}<div class="actions">${btn('discard','Odrzuć kartę','primary','',selected.length!==1||hasPlan||g.swapped>=0)}${btn('stage','Odłóż układ','option','',selected.length<3)}${btn('meld',hasPlan?'Zatwierdź układy':'Wyłóż układ','option','',!(selected.length>=3||hasPlan&&selected.length===0))}${g.swapped>=0?btn('undo','Cofnij podmianę'):''}</div>`;
}
function phoneGame() {
    const g=state.game, mine=g.turn===state.self, end=state.phase==='result'||state.phase==='over';
    if(end) return `${bar()}${gameHeading()}<section class="board"><p class="kicker">${phaseNames[state.phase]}</p><h2>${esc(state.result)}</h2></section><div class="gap">${resultPanel()}</div>`;
    let msg=mine?'Twój ruch':'Ruch: '+state.names[g.turn];
    let detail=phaseNames[state.phase], controls='';
    if(state.mode==='makao' || state.mode==='kanasta') {
        const info=extraTurn(mine); detail=info.detail; controls=info.controls;
    } else if(mine && state.phase==='draw') {
        detail='Dobierz jedną kartę, aby rozpocząć turę.';
        controls=`<div class="actions">${btn('draw','Dobierz zakrytą','primary','stock',g.stock===0&&!g.recycle)}${btn('draw',g.discard<0?'Stos odkryty pusty':'Weź odrzut · '+esc(cardName(g.discard)),'option','discard',g.discard<0)}</div>`;
    } else if(mine && (state.phase==='auction'||state.phase==='contract')) {
        detail=state.phase==='auction'?`Stawka wynosi ${g.bid} pkt.`:'Wybierz ostateczną wartość kontraktu.';
        controls=bidControl();
    } else if(mine && state.phase==='lay') detail='Wyłóż układy lub odrzuć jedną kartę.';
    else if(mine && state.phase==='trick') detail='Wskaż kartę na ręce i zatwierdź zagranie.';
    else if(mine && state.phase==='give') detail='Przekaż po jednej karcie przeciwnikom.';
    return `${bar()}${gameHeading()}<section class="notice-panel tone-${g.turn}"><div class="phone-seat">${portrait}<div><div class="play-title">${esc(msg)}</div><div>${esc(detail)}</div></div></div>${controls}</section>${state.mode==='makao'?reportButtons():''}${handView()}${publicBoard(true)}`;
}
function rules() {
    if(state.mode==='makao' || state.mode==='kanasta') return extraRules();
    if(state.mode==='remik') return `<p>Remik dla 2–4 osób. Gracie pięć rozdań dwiema taliami z czterema jokerami. Wygrywa osoba z najmniejszą sumą punktów karnych.</p><section><h3>Twoja kolej</h3><p>Masz na początku 13 kart. Dobierz jedną ze stosu zakrytego lub odkrytego. W naszym wariancie wierzchni odrzut jest dostępny również przed otwarciem. Możesz wyłożyć karty i dołożyć do układów. Na końcu odrzuć jedną kartę, również przy zamykaniu rozdania.</p></section><section><h3>Pierwsze wyłożenie</h3><p>Przygotuj łącznie przynajmniej 51 punktów, w tym jeden czysty sekwens. Zaznacz każdy układ i użyj „Odłóż układ”, a na koniec „Zatwierdź układy”. Możesz też wyłożyć jeden układ bezpośrednio.</p><p>Sekwens to kolejne karty w jednym kolorze. Komplet to 3–4 karty tej samej wartości w różnych kolorach. As może rozpoczynać sekwens za 1 pkt albo kończyć go za 11 pkt. Figury są warte 10 pkt.</p></section><section><h3>Jokery i punkty</h3><p>W układzie może być jeden joker. Jego oznaczenie pokazuje zastępowaną kartę. Po otwarciu można go podmienić, a następnie użyć od razu w układzie lub dołożyć na stół. Podmianę można cofnąć.</p><p>Po zamknięciu sumujemy karty na ręce każdego gracza. Joker kosztuje 25 pkt, as 11 pkt, figury po 10 pkt, a pozostałe karty według wartości.</p></section>`;
    return `<p>Tysiąc dla 3 osób. Gracie 24 kartami od dziewiątki do asa. Mecz kończy się, kiedy ktoś osiągnie 1000 pkt. Wygrywa najwyższy wynik, równy najwyższy wynik oznacza remis.</p><section><h3>Licytacja i musik</h3><p>Każdy dostaje 7 kart, 3 trafiają do musiku. Pierwszy gracz ma obowiązkowe 100. Pozostali podbijają o wielokrotność 10 lub pasują. Limit to 120 plus wartość meldunków na ręce. Zwycięzca bierze odkryty musik, oddaje każdemu po jednej karcie i ustala ostateczny kontrakt.</p></section><section><h3>Lewy i meldunki</h3><p>Siła kart od najwyższej: A, 10, K, Q, J, 9. Obowiązuje kolor, a przy jego braku atut. Przebij, jeśli możesz. Wychodząc królem lub damą z pary, możesz zameldować od pierwszej lewy. Atutem zostaje kolor meldunku: ♥︎ 100, ♦︎ 80, ♣︎ 60, ♠︎ 40.</p></section><section><h3>Punktacja</h3><p>W lewach A daje 11 pkt, 10 daje 10, K daje 4, Q daje 3, J daje 2, a 9 daje 0. Grający zyskuje lub traci wartość kontraktu. Obrońcy zaokrąglają swój wynik do dziesiątek. Od 800 pkt obrońca zdobywa kolejne punkty wyłącznie jako grający. Mecz kończy się przy 1000 punktów. Jeżeli kilka osób osiągnie próg w tym samym rozdaniu, pierwszeństwo ma rozgrywający, o ile sam go osiągnął. W przeciwnym razie liczy się najwyższy wynik. W tym wariancie rozgrywamy każde rozdanie, bez bomb.</p></section>`;
}
function showPanel(kind, remember=true) {
    const opening=panel!==kind;
    if(remember && !panel) panelTrigger=identity(document.activeElement);
    const oldFocus=identity(document.activeElement);
    const oldSheet=overlay.querySelector('.sheet'), keepScroll=panel===kind && oldSheet ? oldSheet.scrollTop : 0;
    const expanded=panel===kind ? Array.from(overlay.querySelectorAll('details')).map(d=>d.open) : [];
    panel=kind; let title='', content='';
    if(kind==='rules') {title='Zasady · '+modes[state.mode];content=(host?btn('guide',guideSeat<0?'Dodaj prowadzącego':'Posłuchaj z prowadzącym','option'):'')+rules();}
    if(host && kind==='guide') {title='Prowadzący';content=guidePanel();}
    if(host && (kind.startsWith('seatCards/') || kind.startsWith('canBooks/') || kind==='lastTrick')) {
        const detail=tvDetail(kind);
        if(!detail) {window.closePanel();return;}
        title=detail.title; content=detail.content;
    }
    if(kind==='scores') {
        const podium=host && state.scores.length>0;
        title=podium?(state.phase==='over'?'Podium meczu':'Klasyfikacja stołu'):'Wyniki';
        content=`${podium?tvPodium():scoreboard(state.names,state.totals||[],state.mode,state.priorityWinner)}<section><h3>Wyniki rozdań</h3>${roundTable(state.names||[],state.scores||[])}</section>`;
        if(host && state.archive && state.archive.length) content+=`<section><h3>Poprzednie stoły</h3>${state.archive.map(a=>`<details><summary>${modes[a.mode]} · ${a.rounds} rozd. · ${a.complete?'zakończony':'przerwany'}</summary>${scoreboard(a.names,a.totals,a.mode,a.priorityWinner)}${roundTable(a.names,a.scores)}</details>`).join('')}</section>`;
    }
    if(kind==='manage') {
        title='Twój stół';
        content=`<p>${state.url?'Adres dla graczy: '+esc(state.url):'Połącz TV z siecią domową.'} · Kod ${esc(state.pin)}</p>${state.phase==='lobby'&&state.names.length?`<section><h3>Gracze</h3>${state.names.map((n,i)=>`<div class="group">${esc(n)}${btn('remove',state.bots[i]?'Usuń bota':'Zwolnij miejsce','minor',i)}</div>`).join('')}</section>`:''}<div class="actions">${btn('resetAsk','Otwórz nowy stół')}</div>`;
    }
    if(kind==='resetAsk') {
        title='Otworzyć nowy stół?';
        content=`<p>Zakończone rozdania trafią do historii. Bieżące rozdanie zostanie zamknięte, a gracze dołączą do nowego stołu nowym kodem.</p><div class="actions">${btn('close','Wróć do gry','primary')}${btn('reset','Otwórz nowy stół','danger')}</div>`;
    }
    if(kind==='manage' && state.url && state.phase!=='lobby') content+=`<canvas id="qr-rejoin" aria-label="Kod QR powrotu do gry"></canvas>`;
    overlay.innerHTML=`<div class="sheet-back"><section class="sheet" role="dialog" aria-modal="true" aria-labelledby="sheet-title"><div class="sheet-head"><h2 id="sheet-title">${esc(title)}</h2>${btn('close','Zamknij')}</div>${content}</section></div>`;
    if(kind==='manage') paintQR('qr-rejoin');
    Array.from(overlay.querySelectorAll('details')).forEach((d,i)=>{d.open=!!expanded[i];});
    if(host && !focusBy(overlay,oldFocus)) overlay.querySelector('button').focus();
    overlay.querySelector('.sheet').scrollTop=keepScroll;
    if(opening && host && kind==='scores') animatePodium();
    if(host) syncCompanion();
}
window.closePanel=function(){
    if(!panel) return false;
    panel=''; overlay.innerHTML='';
    if(host) syncCompanion();
    if(host && !focusBy(root,panelTrigger)) focusBy(root,state.phase==='lobby'?'mode|'+state.mode:'scores|');
    return true;
};


function render() {
    if(!state) return;
    const was=identity(document.activeElement);
    const inputFocus=document.activeElement && document.activeElement.tagName==='INPUT'?document.activeElement.id:'';
    const end=state.phase==='lobby';
    root.className=host?(end?'shell':'shell tv-playing'):'phone';
    if(host) root.innerHTML=bar()+(end?hostLobby():hostGame());
    else if(state.self<0) root.innerHTML=joinPhone();
    else root.innerHTML=end?mobileLobby():phoneGame();
    if(host) {
        paintQR();
        if(!panel && !focusBy(root,focusPending||was))
            focusBy(root,end?(was==='addBot|' && state.humans && !state.canAddBot?'start|':'mode|'+state.mode):state.phase==='result'?'next|':state.phase==='over'?'resetAsk|':'scores|');
        focusPending='';
    } else {
        const marked=root.querySelector('.hand .just-drawn');
        if(marked) root.querySelectorAll('.hand .just-drawn').forEach(el=>el.style.setProperty('--draw-delay', (drawEndsAt-performance.now()-drawDuration)+'ms'));
        if(inputFocus && document.getElementById(inputFocus)) document.getElementById(inputFocus).focus();
    }
    if(panel) {
        if(!host && state.self<0 && panel!=='rules') window.closePanel();
        else showPanel(panel,false);
    }
    else if(host) syncCompanion();
}
function applyState(fresh, action=false) {
    if(!fresh || (state && fresh.v<state.v)) return;
    const recovered=offline || stageNeedsSync, old=state;
    if(host && guideLines.length && old && old.mode!==fresh.mode) stopGuideReading();
    if(!document.hidden) stageNeedsSync=false;
    offline=false;
    const changed=!old || old.v!==fresh.v || old.url!==fresh.url || old.self!==fresh.self;
    const pauseChanged=syncReportPause(fresh);
    const cue=fresh.game && fresh.game.recentDraw;
    if(cue) {
        const until=performance.now()+cue.remainingMs;
        const previous=old && old.game && old.game.recentDraw;
        drawEndsAt=previous && previous.id===cue.id?Math.min(drawEndsAt,until):until;
    } else drawEndsAt=0;
    if(action || !old || old.phase!==fresh.phase || old.round!==fresh.round || old.self!==fresh.self ||
        (old.game && fresh.game && old.game.turn!==fresh.game.turn)) { selected=[]; staged=[]; canPlan=[]; demandRank=demandSuit=-2; }
    if(fresh.mode==='makao' && fresh.game && fresh.game.drawnOffer!=null &&
        (action || !old || !old.game || old.game.drawnOffer!==fresh.game.drawnOffer)) selected=[fresh.game.drawnOffer];
    state=fresh;
    if(changed || recovered || action || pauseChanged) {
        render();
        if(old && fresh.v>old.v && !recovered) animateStage(old,fresh);
    }
}
async function request(path,data,get=false) {
    const headers={'X-Table-Client':'1'};
    if(host) headers['X-Table-Host']=key;
    else headers['X-Seat']=ticket;
    const options={method:get?'GET':'POST',headers,cache:'no-store'};
    if(!get) {
        headers['Content-Type']='application/x-www-form-urlencoded;charset=UTF-8';
        options.body=new URLSearchParams(data).toString();
    }
    const controller=typeof AbortController==='function'?new AbortController():null;
    const timer=controller?setTimeout(()=>controller.abort(),6000):0;
    if(controller) options.signal=controller.signal;
    try {
        const response=await fetch(path,options);
        if(response.status===204) return null;
        const value=await response.json();
        if(!response.ok) {const error=new Error(value.error||'Nie udało się wykonać ruchu.');error.status=response.status;throw error;}
        return value;
    } finally {clearTimeout(timer);}
}
async function poll(force=false) {
    if(getting || busy) return;
    getting=true;
    try {
        const q=new URLSearchParams();
        if(state && !force){q.set('v',state.v);if(host) q.set('url',state.url||'');}
        const fresh=await request('/api/state?'+q.toString(),null,true);
        if(fresh) applyState(fresh);
        else {
            if(!document.hidden) stageNeedsSync=false;
            if(offline){offline=false;render();}
        }
    } catch(_) {
        if(!offline){offline=true;if(state)render();else root.innerHTML='<div class="boot"><b class="brand">Przy Stole</b><p>Łączenie… Sprawdź, czy telefon i TV są w tej samej sieci.</p></div>';}
    } finally {getting=false;}
}
async function send(path,data) {
    if(busy) return; busy=true;
    try {
        data.v=String(state.v);
        const fresh=await request(path,data);
        if(path==='/api/join') writeStore('localStorage','stol-name',draftName);
        if(data.action==='reset') window.closePanel();
        applyState(fresh,true);
    } catch(e) {say(e.status?e.message:'Przerwano połączenie. Trwa odświeżanie stołu.');}
    finally {busy=false;poll(true);}
}
function sift(id) {
    const at=selected.indexOf(id);
    if(state.phase==='makaoTurn') {
        const previousRank=selected.length?rank(selected[0]):null;
        if(at>=0) selected.splice(at,1);
        else if(state.game.drawnOffer==null && selected.length && rank(selected[0])===rank(id)) selected.push(id);
        else selected=[id];
        const lead=selected.findIndex(c=>state.game.legal.includes(c));
        if(lead<0) selected=[];
        else if(lead>0) selected.unshift(selected.splice(lead,1)[0]);
        if(!selected.length || rank(selected[0])!==previousRank) demandRank=demandSuit=-2;
    }
    else if(at>=0) selected.splice(at,1);
    else if(state.phase==='trick') selected=[id];
    else if(state.phase==='give') {if(selected.length>=2){say('Wybierz ponownie kartę, aby ją odznaczyć.');return;}selected.push(id);}
    else selected.push(id);
    render();
}
function click(action,val) {
    if(action==='close'){window.closePanel();return;}
    if(host && guideClick(action,val)) return;
    if(host && action==='canBooks'){showPanel('canBooks/'+val);return;}
    if(host && action==='seatCards'){showPanel('seatCards/'+val);return;}
    if(host && action==='lastTrick'){showPanel('lastTrick');return;}
    if(host && action==='podium'){showPanel('scores');return;}
    if(['rules','scores','manage','resetAsk'].includes(action)){showPanel(action);return;}
    if(busy) return;
    if(host) {
        if(action==='mode' && state.mode===val) return;
        const params={action};
        if(action==='mode'){params.mode=val;focusPending='mode|'+val;}
        if(action==='remove')params.seat=val;
        send('/api/host',params); return;
    }
    if(action==='sort'){sorting=sorting==='suit'?'rank':'suit';render();return;}
    if(action==='card'){sift(Number(val));return;}
    if((state.mode==='makao'||state.mode==='kanasta') && extraClick(action,val)) return;
    if(action==='stage'){if(selected.length>=3){staged.push(selected.slice());selected=[];render();}return;}
    if(action==='unstage'){staged.splice(Number(val),1);render();return;}
    const p={action};
    if(action==='draw')p.from=val;
    if(action==='declare'||action==='bid')p.value=document.getElementById('amount').value;
    if(action==='give')p.cards=selected.join(',');
    if(action==='play'||action==='marry'){p.action='play';p.card=selected[0];p.meld=action==='marry'?'1':'0';}
    if(action==='meld')p.groups=staged.concat(selected.length?[selected]:[]).map(g=>g.join(',')).join('|');
    if(action==='discard')p.card=selected[0];
    if(action==='attach'||action==='swap'){p.index=val;p.cards=selected.join(',');}
    send('/api/player',p);
}
document.addEventListener('click',e=>{
    const button=e.target.closest('button[data-act]');
    if(button&&!button.disabled){
        if(host && document.activeElement!==button) button.focus();
        click(button.dataset.act,button.dataset.val||'');
        return;
    }
    if(e.target.classList.contains('sheet-back'))window.closePanel();
});
document.addEventListener('input',e=>{if(e.target.id==='name')draftName=e.target.value;if(e.target.id==='pin')draftPin=e.target.value;});
root.addEventListener('animationend',e=>{
    if(e.animationName==='draw-pulse' || e.animationName==='draw-steady') e.target.classList.remove('just-drawn');
});
document.addEventListener('submit',e=>{
    if(e.target.id!=='join-form')return;
    e.preventDefault();draftName=document.getElementById('name').value.trim();draftPin=document.getElementById('pin').value.trim();
    send('/api/join',{name:draftName,pin:draftPin});
});
document.addEventListener('keydown',e=>{
    if((e.key==='Escape'||e.key==='Backspace') && panel){e.preventDefault();window.closePanel();return;}
    if(!host || !['ArrowUp','ArrowDown','ArrowLeft','ArrowRight'].includes(e.key))return;
    const scope=panel?overlay:root, options=Array.from(scope.querySelectorAll('button:not(:disabled),summary')).filter(b=>b.offsetWidth && b.offsetHeight);
    const active=document.activeElement;
    if(!options.includes(active)){if(options.length)options[0].focus();e.preventDefault();return;}
    const origin=active.getBoundingClientRect(),ox=origin.left+origin.width/2,oy=origin.top+origin.height/2;
    const horizontal=e.key==='ArrowLeft'||e.key==='ArrowRight', direction=e.key==='ArrowLeft'||e.key==='ArrowUp'?-1:1;
    let best=null, weight=Infinity;
    for(const element of options) {
        if(element===active)continue;
        const r=element.getBoundingClientRect(),dx=r.left+r.width/2-ox,dy=r.top+r.height/2-oy;
        const distance=(horizontal?dx:dy)*direction, cross=Math.abs(horizontal?dy:dx);
        if(distance<3)continue;
        const aligned=horizontal?(r.top<origin.bottom-2 && r.bottom>origin.top+2):(r.left<origin.right-2 && r.right>origin.left+2);
        const score=distance+cross*(aligned?.55:3.5);
        if(score<weight){weight=score;best=element;}
    }
    if(best){e.preventDefault();best.focus();}
    else if(panel && !horizontal){const sheet=overlay.querySelector('.sheet');if(sheet){sheet.scrollTop+=direction*sheet.clientHeight*.6;e.preventDefault();}}
});
window.addEventListener('pageshow',()=>poll(true));
window.addEventListener('online',()=>poll(true));
document.addEventListener('visibilitychange',()=>{if(!document.hidden)poll(true);});
async function loop(){await poll();setTimeout(loop,document.hidden?2800:850);}
loop();

