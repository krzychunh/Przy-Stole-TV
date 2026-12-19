
'use strict';

// Clockwise around the television, starting at the bottom edge.
const tvPlaces = {
    2: ['south','north'],
    3: ['south','west','east'],
    4: ['south','west','north','east']
};
const tvSideNames = {south:'dół', west:'lewa strona', north:'góra', east:'prawa strona'};

function tvSeatLabel(seat) {
    return `Miejsce ${seat+1} · ${tvSideNames[tvPlaces[state.count][seat]]}`;
}

function tvCard(id, as, source=-1, owner=-1) {
    const tagged=source>=0 && source!==owner;
    const mark=tagged?`<small class="tv-source" aria-label="Dołożono z miejsca ${source+1}">M${source+1}</small>`:'';
    return `<span class="tv-face${tagged?' tv-tagged':''}" data-card="${id}">${card(id,{as})}${mark}</span>`;
}

function tvMeld(m) {
    return `<span class="tv-meld${m.cards.length>6?' tv-long-meld':''}" role="group" aria-label="${m.run?'Sekwens':'Komplet'}, ${m.points} punktów">${m.cards.map((id,k)=>tvCard(id,m.as[k],m.by[k],m.owner)).join('')}</span>`;
}

// Keep each meld whole on the overview. The seat opens every meld at reading size.
function tvMeldPile(groups, seat, budget) {
    if(!groups.length) return '';
    let first=groups.length-1, cards=groups[first].cards.length;
    while(first>0 && cards+groups[first-1].cards.length<=budget) cards+=groups[--first].cards.length;
    const shown=groups.slice(first);
    const caption=first>0?`Pokaż wszystkie (${groups.length})`:'Powiększ';
    const more=first>0?`<span class="tv-overflow">${caption} <span aria-hidden="true">›</span></span>`:'';
    const name=seat<0?'Wspólne układy':`Układy gracza ${state.names[seat]}, miejsce ${seat+1}`;
    return `<button type="button" class="tv-pile${cards>=8?' tv-crowded':''}" data-act="seatCards" data-val="${seat}" aria-label="${esc(name)}. ${caption}"><span class="tv-melds">${shown.map(tvMeld).join('')}</span>${more}</button>`;
}

function tvTrick() {
    const g=state.game;
    const last=!g.trick.length && g.last.length>0;
    return { cards:last?g.last:g.trick, lead:last?g.lastLead:g.opening, winner:last?g.lastWinner:-1 };
}

function tvPlace(seat, side, groups, trick) {
    const g=state.game, active=g.turn===seat, winner=trick && trick.winner===seat;
    let played='';
    if(groups) {
        const budget=state.count===4 && (side==='west'||side==='east')?10:17;
        played=tvMeldPile(groups,seat,budget);
    } else if(trick) {
        const index=(seat-trick.lead+state.count)%state.count;
        if(index<trick.cards.length) played=`<div class="tv-trick-card">${tvCard(trick.cards[index])}</div>`;
    }
    if(state.mode==='kanasta') played=canSeatPile(seat);
    let badge='';
    if(state.mode==='makao') {
        if(g.called[seat]) badge+='<span class="tv-won-label">Makao!</span>';
        const total=g.sleepAssigned[seat];
        if(total) {
            const progress=(total-g.sleeping[seat])+' z '+total;
            badge+='<span class="sleep-badge" aria-label="Pominięte kolejki: '+progress+'">'+
                (total===1?'Postój':'Postój · '+progress)+'</span>';
        }
    }
    const activeMark=active?'<span class="tv-active-label">Ruch</span>':'';
    const winMark=winner?'<span class="tv-won-label">Wzięta lewa</span>':'';
    return `<article data-seat="${seat}" class="tv-seat tone-${seat} tv-${side}${active?' tv-active':''}${winner?' tv-won':''}">
      <header class="tv-nameplate">${portrait}<span class="tv-seat-label">${tvSeatLabel(seat)}${state.mode==='kanasta' && g.teams?' · Para '+(seat%2?'B':'A'):''}</span><span class="tv-player"><strong>${esc(state.names[seat])}</strong>${activeMark}${winMark}${badge}</span><span class="tv-hand-count">W ręce: ${g.counts[seat]}</span></header>
      ${played}</article>`;
}

function tvCenter() {
    const g=state.game;
    if(state.mode==='makao'||state.mode==='kanasta') return extraCenter();
    if(state.mode==='remik') {
        const empty='<span class="tv-empty-card" aria-label="Pusty stos">—</span>';
        return `<div class="tv-core tv-piles"><div class="tv-stock"><span class="tv-core-label">Stos · ${g.stock}</span>${g.stock?'<span class="tv-deck">'+card(-1)+'</span>':empty}</div>
            <div class="tv-discard"><span class="tv-core-label">Odrzut</span>${g.discard>=0?tvCard(g.discard):empty}</div></div>`;
    }
    const auction=state.phase==='auction';
    const trump=g.trump<0?'Brak atu':`Atut ${symbols[g.trump]} ${suits[g.trump]}`;
    const kitty=g.kitty?`<span class="tv-kitty"><span class="tv-core-label">Odkryty musik</span><span class="tv-kitty-cards">${g.kitty.map(id=>tvCard(id)).join('')}</span></span>`:'';
    const trickTotal=g.tricks.reduce((sum,n)=>sum+n,0);
    const trickLabel=auction?'Licytacja':g.kitty?'Kontrakt':g.trick.length || !trickTotal?`Lewa ${trickTotal+1} / 8`:`Ostatnia lewa · ${trickTotal} / 8`;
    return `<div class="tv-core tv-contract"><span class="tv-core-label">${trickLabel}</span><b class="tv-bid">${g.bid} <small>pkt</small></b><span>${esc(state.names[g.declarer])}</span><span class="tv-trump">${trump}</span>${kitty}</div>`;
}

function tvPoints(end) {
    const names=state.names.map((n,i)=>`<th scope="col" class="tone-${i}"><span class="score-pin"></span>${esc(n)}</th>`).join('');
    const totals=state.totals.map(n=>`<td>${n}</td>`).join('');
    const last=end && state.scores.length?state.scores[state.scores.length-1]:null;
    const row=last?`<tr><th scope="row">Rozdanie ${state.round}</th>${last.map(n=>`<td>${n}</td>`).join('')}</tr>`:'';
    return `<div class="tv-points"><table aria-label="Tabela wyników"><thead><tr><th scope="col">Wyniki</th>${names}</tr></thead><tbody>${row}<tr><th scope="row">${state.mode==='remik'?'Suma punktów karnych':'Suma punktów'}</th>${totals}</tr></tbody></table></div>`;
}

function tvPodium() {
    const qualifier=state.mode==='remik'?'pkt karnych':'pkt';
    const people=scorePlaces(state.names,state.totals,state.mode,state.priorityWinner).map(({seat,place,name})=>
        `<li class="podium-place tone-${seat}" data-rank="${place}"><span class="rank">Miejsce ${place}</span>
        ${portrait}<strong>${esc(name)}</strong><span class="podium-score">${state.totals[seat]} <small>${qualifier}</small></span></li>`);
    return `<ol class="podium" aria-label="Klasyfikacja po rozegranych rozdaniach">${people.join('')}</ol>`;
}

function hostGame() {
    const g=state.game, remik=state.mode==='remik', end=state.phase==='result'||state.phase==='over';
    const trick=state.mode==='tysiac' && ['trick','result','over'].includes(state.phase)?tvTrick():null;
    const seats=tvPlaces[state.count].map((side,i)=>tvPlace(i,side,remik?g.melds.filter(m=>m.owner===i):null,trick));
    const shared=remik?g.melds.filter(m=>m.owner<0):[];
    const old=shared.length?`<section class="tv-shared"><div><h2>Wspólne układy</h2><p>Wyłożone przed aktualizacją</p></div>${tvMeldPile(shared,-1,17)}</section>`:'';
    const foreign=remik && g.melds.some(m=>m.by.some(s=>s>=0 && s!==m.owner));
    const legend=remik && g.melds.length?`<span class="tv-legend">${foreign?'M = miejsce dokładającego · ':''}Wybierz układ i naciśnij OK, aby go powiększyć.</span>`:'';
    const lastButton=state.mode==='tysiac' && g.last.length?btn('lastTrick','Ostatnia lewa','minor'):'';
    const next=end?(state.phase==='result'?btn('next','Następne rozdanie','primary'):btn('resetAsk','Nowy stół','primary')):'';
    const status=end?state.result:g.note;
    const batch=state.mode==='makao' && g.lastGroup.length>1?'<span class="tv-legend">Ostatnie zagranie · '+
        g.lastGroup.map(id=>rankText(rank(id))+symbols[suit(id)]).join('  ')+'</span>':'';
    return `<div class="tv-heading"><div class="tv-title"><h1>${modes[state.mode]}</h1><span class="round">Rozdanie ${state.round}${remik?' / 5':''}</span></div><div class="tv-tools"><span class="tv-phase">${phaseNames[state.phase]}</span>${lastButton}${state.phase==='over'?btn('podium','Pokaż podium','option'):''}${next}</div></div>
      <div class="tv-arena${guideSeat>=0?' with-companion':''}"><section class="tv-felt tv-count-${state.count} tv-${state.mode}" aria-label="Stół i miejsca graczy"><span class="tv-light" aria-hidden="true"></span>${seats.join('')}${tvCenter()}</section>${guideSeat>=0?companionStation():''}</div>
      ${old}<div class="tv-note${end?' round-result':''}"><span>${esc(status)}</span>${legend}${batch}</div>${tvPoints(end)}`;
}

function tvDetail(kind) {
    const g=state.game;
    if(!g) return null;
    if(kind.startsWith('canBooks/') && state.mode==='kanasta') return canDetail(Number(kind.split('/')[1]));
    if(kind==='lastTrick' && state.mode==='tysiac' && g.last.length) {
        const plays=g.last.map((id,i)=>{
            const seat=(g.lastLead+i)%state.count;
            return `<div class="tv-detail-trick"><div>${tvCard(id)}</div><div><span class="tv-seat-label">${tvSeatLabel(seat)}</span><strong>${esc(state.names[seat])}</strong></div>${seat===g.lastWinner?'<span class="tv-won-label">Wzięta lewa</span>':''}</div>`;
        });
        return {title:'Ostatnia lewa',content:`<div class="tv-detail">${plays.join('')}</div>`};
    }
    if(!kind.startsWith('seatCards/') || state.mode!=='remik') return null;
    const seat=Number(kind.slice('seatCards/'.length));
    if(!Number.isInteger(seat) || seat< -1 || seat>=state.count) return null;
    const rows=g.melds.filter(m=>m.owner===seat).map(m=>{
        const credits=[];
        m.cards.forEach((id,k)=>{
            const who=m.by[k];
            if(who>=0 && who!==m.owner) credits.push(`${esc(cardName(id))} · ${esc(state.names[who])} (miejsce ${who+1})`);
        });
        return `<section class="tv-detail-meld"><h3>${m.run?'Sekwens':'Komplet'} · ${m.points} pkt</h3>${tvMeld(m)}${credits.length?`<p>Dołożone karty: ${credits.join(' / ')}</p>`:''}</section>`;
    });
    const label=seat<0?'Wyłożone przed aktualizacją':tvSeatLabel(seat);
    return {title:seat<0?'Wspólne układy':`Układy · ${state.names[seat]}`,content:`<div class="tv-detail"><p class="tv-seat-label">${label}</p>${rows.join('')}</div>`};
}

