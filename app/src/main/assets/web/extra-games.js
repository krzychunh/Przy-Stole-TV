'use strict';

let canPlan = [], wildRank = 0, demandSuit = -2, demandRank = -2;
let reportPauseTimer = 0, reportPaused = false;

function syncReportPause(fresh) {
    clearTimeout(reportPauseTimer);
    const ms=fresh.mode==='makao' && fresh.game && fresh.game.waitMs || 0;
    const changed=reportPaused!==(ms>0);
    reportPaused=ms>0;
    if(reportPaused) reportPauseTimer=setTimeout(()=>{reportPaused=false;render();},ms);
    return changed;
}

function scorePlaces(names,totals,mode,priority) {
    const partners=mode==='kanasta' && names.length===4;
    return standings(partners?totals.slice(0,2):totals,mode,priority).map(entry=>({
        ...entry, name:partners?names[entry.seat]+' i '+names[entry.seat+2]:names[entry.seat]
    }));
}
function canSide(seat) { return state.game.teams?seat%2:seat; }
function sideName(side) {
    return state.game.teams?'Para '+(side?'B':'A')+' · '+state.names[side]+' i '+state.names[side+2]:state.names[side];
}
function demandText(g) {
    if(g.fours) return 'Uśpienie · '+sleepCount(g.fours)+' do odbicia';
    if(g.attack) return 'Atak · do dobrania '+g.attack;
    if(g.wantSuit>=0) return 'Żądany kolor · '+symbols[g.wantSuit]+' '+suits[g.wantSuit];
    if(g.wantRank>=0) return 'Żądana wartość · '+(g.wantRank===13?'K♦ lub K♣':rankText(g.wantRank));
    return 'Dopasuj kolor lub wartość.';
}
function sleepCount(n) {
    if(n===1) return '1 kolejka';
    const few=n%10>=2 && n%10<=4 && !(n%100>=12 && n%100<=14);
    return n+(few?' kolejki':' kolejek');
}
function canSelectMakao(id) {
    const g=state.game;
    if(g.legal.includes(id)) return true;
    if(g.drawnOffer!=null || !selected.length || rank(id)!==rank(selected[0])) return false;
    return rank(id)!==13 || (!g.attack && g.wantRank!==13);
}
function reportButtons() {
    const reports=state.game.reports || [];
    if(!reports.length) return '';
    return '<section class="report-panel"><h2>Ostatnia karta</h2><div class="actions">'+reports.map(r=>
        btn('reportMakao','Stop Makao! · '+esc(state.names[r.target]),'option',r.target+'|'+r.event)).join('')+
        '</div><p class="help">Zgłoś przed następnym ruchem. Kara wynosi 5 kart.</p></section>';
}
function extraTurn(mine) {
    const g=state.game;
    if(state.mode==='makao') {
        const assigned=g.sleepAssigned[state.self], left=g.sleeping[state.self];
        if(assigned) return {
            detail:assigned===1?'Śpisz tę kolejkę.':'Śpisz przez '+sleepCount(assigned)+'. '+
                (left?'Do pominięcia jeszcze '+sleepCount(left)+'.':'Postój właśnie się kończy.'),
            controls:''
        };
        if(mine && g.drawnOffer!=null) return {
            detail:'Dobierasz '+cardName(g.drawnOffer)+'. Możesz zagrać tę kartę od razu.',
            controls:'<div class="actions">'+btn('makaoPass','Zachowaj kartę i zakończ turę','option')+'</div>'
        };
        if(g.fours && mine) return {
            detail:'Uśpienie · '+sleepCount(g.fours)+'. Odbij czwórką lub wybierz „Śpię”.',
            controls:'<div class="actions">'+btn('makaoSleep','Śpię · '+sleepCount(g.fours),'option','',reportPaused)+'</div>'
        };
        const label=!g.drawable?'Spasuj · pusta pula':g.attack?'Przyjmij karę · '+Math.min(g.attack,g.drawable):'Dobierz kartę';
        return {
            detail:mine && reportPaused?'Chwila na zgłoszenie braku Makao przez pozostałych graczy.':demandText(g),
            controls:mine && (g.attack || !g.legal.length)?'<div class="actions">'+btn('makaoDraw',label,'option','',reportPaused)+'</div>':''
        };
    }
    const side=canSide(g.turn), count=g.melds.filter(m=>m.owner===side && m.cards.length>=7).length;
    const opened=g.melds.some(m=>m.owner===side);
    let detail=(g.teams?sideName(side)+' · ':'')+(opened?'Kanasty: '+count+' / '+g.required:'Otwarcie: '+g.threshold[side]+' pkt');
    let controls='';
    if(mine && state.phase==='canDraw') {
        const take=Array.isArray(g.proof);
        controls='<div class="actions">'+btn('canDraw',g.stock?'Dobierz '+(g.drawCount===1?'kartę':'2 karty'):'Zakończ rozdanie','primary','',!!g.mustTake)+
            (take?btn('canTake','Weź odkryty stos · '+g.pileSize,'option'):'')+'</div>';
        if(take) controls+='<p class="help">'+(g.proof.length?'Na stół trafią '+g.proof.map(id=>esc(cardName(id))).join(', ')+' oraz karta z wierzchu.':'Wierzchnia karta trafi do gotowego układu.')+
            (!opened?' Możesz przygotować dodatkowe układy z ręki do otwarcia.':'')+'</p>';
    }
    return {detail,controls};
}
function optionList(id,caption,entries,choice) {
    return '<label class="choice-select">'+caption+' <select id="'+id+'">'+entries.map(([value,label])=>
        '<option value="'+value+'" '+(value===choice?'selected':'')+'>'+esc(label)+'</option>').join('')+'</select></label>';
}
function demandButtons(action,title,entries,chosen) {
    return '<fieldset class="demand-pick"><legend>'+title+'</legend><div class="actions">'+entries.map(([value,label])=>
        '<button type="button" class="option" data-act="'+action+'" data-val="'+value+'" aria-pressed="'+(value===chosen)+'">'+esc(label)+'</button>'
    ).join('')+'</div></fieldset>';
}
function makaoChoices() {
    const g=state.game, id=selected[0], remaining=g.hand.length-selected.length;
    let valid=selected.length>0 && !reportPaused && g.legal.includes(id);
    const penultimate=selected.length?remaining===1:g.hand.length===2;
    let choice='';
    if(!selected.length && g.hand.length>1) {
        const ace=g.legal.some(c=>rank(c)===1), jack=g.legal.some(c=>rank(c)===11);
        if(ace || jack) choice='<p class="help">'+(ace?'Zaznacz asa, aby zażądać koloru. ':'')+
            (jack?'Zaznacz waleta, aby wybrać wartość lub zagrać bez żądania.':'')+'</p>';
    }
    if(valid && remaining>0) {
        if(rank(id)===1) {
            choice=demandButtons('wantSuit',g.wantSuit>=0?'Zmień żądany kolor':'Jakiego koloru żądasz?',
                suits.map((s,i)=>[i,symbols[i]+' '+s]),demandSuit);
            valid=demandSuit>=0;
        }
        if(rank(id)===11) {
            const ranks=[[-1,'Brak żądania'], ...[5,6,7,8,9,10].map(r=>[r,r]), [13,'K♦ lub K♣']];
            choice=demandButtons('wantRank',g.wantRank>=0 || g.wantSuit>=0?'Zmień lub odwołaj żądanie':'Żądanie waleta',ranks,demandRank);
            valid=ranks.some(([value])=>value===demandRank);
        }
    }
    if(selected.length && g.drawnOffer==null && g.hand.some(c=>rank(c)===rank(id) && !selected.includes(c) && canSelectMakao(c)))
        choice+='<p class="help">Możesz zaznaczyć więcej kart tej wartości. Ostatnia zaznaczona trafi na wierzch.</p>';
    const label=selected.length && remaining===0?'Po makale!':g.fours?'Odbij uśpienie'+(selected.length?' · '+(g.fours+selected.length):''):
        selected.length>1?'Zagraj karty · '+selected.length:'Zagraj kartę';
    return choice+(penultimate?'<p class="help">„Makao!” jednocześnie zagrywa zaznaczone karty i zapowiada ostatnią kartę.</p>':'')+
        '<div class="actions">'+(penultimate?btn('makaoCall','Makao!','primary','',!valid):'')+
        btn('makaoPlay',label,penultimate?'option':'primary','',!valid)+'</div>';
}
function canReserved() {
    const base=state.phase==='canDraw' && state.game.proof || [];
    return base.concat(...canPlan.map(g=>g.cards));
}
function naturalRanks() { return [...new Set(selected.filter(c=>c<104 && rank(c)!==2).map(rank))]; }
function wildOptions() {
    return [...new Set(state.game.melds.filter(m=>m.owner===canSide(state.self)).map(m=>m.rank)
        .concat(canPlan.map(g=>g.rank)))].filter(r=>r!==3);
}
function selectedGroup() {
    if(!selected.length) return null;
    const ranks=naturalRanks();
    if(ranks.length>1) return null;
    let r=ranks[0];
    if(r===undefined) {
        const opts=wildOptions();
        r=opts.includes(wildRank)?wildRank:opts[0];
    }
    return r===undefined?null:{rank:r,cards:selected.slice()};
}
function extraChoices() {
    if(state.mode==='makao') return makaoChoices();
    const g=state.game, draw=state.phase==='canDraw', group=selectedGroup();
    const valid=!selected.length || !!group;
    const remove=canPlan.map((q,i)=>'<div class="group"><div class="cards">'+q.cards.map(c=>card(c)).join('')+'</div>'+
        btn('canUnstage','Usuń','minor',i)+'</div>').join('');
    const opts=wildOptions();
    const pick=selected.length && !naturalRanks().length && opts.length?optionList('target-rank','Do układu',opts.map(r=>[r,rankText(r)]),wildRank):'';
    const stage=btn('canStage','Odłóż układ','option','',!group);
    const finish=draw?btn('canTake','Weź stos z układami','primary','',!valid):
        btn('canMeld',canPlan.length?'Zatwierdź układy':'Wyłóż układ','primary','',!valid || (!group && !canPlan.length));
    const discard=draw?'':btn('canDiscard','Odrzuć kartę','option','',selected.length!==1 || !!canPlan.length);
    return (remove?'<p class="label">Przygotowane układy</p>'+remove:'')+pick+'<div class="actions">'+
        (!draw || selected.length || canPlan.length?finish:'')+stage+discard+'</div>';
}
function extraClick(action,value) {
    const g=state.game;
    if(action==='wantSuit' || action==='wantRank') {
        if(action==='wantSuit') demandSuit=Number(value); else demandRank=Number(value);
        render(); return true;
    }
    if(action==='reportMakao') {
        const [target,event]=value.split('|');
        send('/api/player',{action,target,event}); return true;
    }
    if(action==='makaoPlay' || action==='makaoCall') {
        if(selected.length) send('/api/player',{action:'makaoPlay',cards:selected.join(','),call:action==='makaoCall'?'1':'0',suit:demandSuit,rank:demandRank});
        return true;
    }
    if(action==='canStage') {
        const group=selectedGroup();
        if(group) {canPlan.push(group);selected=[];render();} return true;
    }
    if(action==='canUnstage') {canPlan.splice(Number(value),1);render();return true;}
    if(action==='canDiscard') {
        if(selected.length===1) send('/api/player',{action,card:selected[0]});
        return true;
    }
    if(action==='canMeld' || action==='canTake') {
        const group=selectedGroup();
        if(selected.length && !group) {say('Wybierz karty jednej wartości lub wskaż układ dla kart zastępczych.');return true;}
        if(action==='canTake' && !Array.isArray(g.proof)) return true;
        const groups=canPlan.concat(group?[group]:[]).map(q=>q.rank+':'+q.cards.join(',')).join('|');
        send('/api/player',{action,groups}); return true;
    }
    return false;
}
document.addEventListener('change',e=>{
    if(e.target.id==='target-rank') wildRank=Number(e.target.value);
});
function bookLabel(m) {
    return rankText(m.rank)+' · '+m.cards.length+(m.cards.length>=7?(m.clean?' · czysta':' · mieszana'):' / 7');
}
function canSeatPile(seat) {
    const g=state.game, side=canSide(seat), books=g.melds.filter(m=>m.owner===side), red=g.reds[side].length;
    if(!red && !books.length) return '';
    const brief=seat===side?books.slice(-2).map(m=>'<span class="book-chip">'+esc(bookLabel(m))+'</span>').join(''):'';
    const more=red?' • 3♥/♦ × '+red:'';
    return '<button class="can-books" data-act="canBooks" data-val="'+side+'" aria-label="Układy: '+esc(sideName(side))+'">'+brief+
        '<span>'+ (g.teams?'Układy pary':'Układy')+' · '+books.length+more+' ›</span></button>';
}
function canDetail(side) {
    const g=state.game;
    if(!Number.isInteger(side) || side<0 || side>=g.reds.length) return null;
    const books=g.melds.filter(m=>m.owner===side);
    const items=books.map(m=>'<section><h3>'+esc(bookLabel(m))+'</h3><div class="cards">'+m.cards.map((id,i)=>
        tvCard(id,null,m.by[i],side)).join('')+'</div></section>').join('');
    const red=g.reds[side];
    return {title:sideName(side),content:'<div class="tv-detail">'+items+(red.length?'<section><h3>Czerwone trójki</h3><div class="cards">'+
        red.map(id=>tvCard(id)).join('')+'</div></section>':'')+'</div>'};
}
function extraCenter() {
    const g=state.game, makao=state.mode==='makao';
    const face=g.discard>=0?tvCard(g.discard):'<span class="tv-empty-card">—</span>';
    let detail=makao?demandText(g):g.frozen?'Zamrożony dla gracza':'Stos odkryty';
    if(makao && !g.attack && !g.fours && g.wantSuit<0 && g.wantRank<0) detail='';
    const deck=g.stock?'<span class="tv-deck">'+card(-1)+'</span>':'<span class="tv-empty-card">—</span>';
    return '<div class="tv-core"><div class="tv-piles"><div class="tv-stock"><span class="tv-core-label">Pula · '+g.stock+
        '</span>'+deck+'</div><div class="tv-discard"><span class="tv-core-label">'+(makao?'Na stole':'Odrzut · '+g.pileSize)+'</span>'+
        face+'</div></div>'+(detail?'<div class="table-demand">'+esc(detail)+'</div>':'')+'</div>';
}
function extraBoard() {
    const g=state.game, makao=state.mode==='makao';
    let body='<div class="line"><span class="label">'+(makao?'Ostatnia karta':'Odrzut · '+g.pileSize)+'</span>'+
        (g.discard>=0?card(g.discard):'—')+'<span class="help">W puli: '+g.stock+'</span></div>';
    if(makao && g.lastGroup.length>1) body+='<div class="board-line"><p class="label">Ostatnie zagranie · '+esc(state.names[g.lastPlayer])+'</p><div class="cards">'+g.lastGroup.map(id=>card(id)).join('')+'</div></div>';
    if(!makao) {
        body+=g.reds.map((red,side)=>{
            const books=g.melds.filter(m=>m.owner===side);
            return '<div class="board-line"><p class="label">'+esc(sideName(side))+'</p>'+
                (books.length?books.map(m=>'<div class="group"><strong>'+esc(bookLabel(m))+'</strong><span class="cards">'+m.cards.map(c=>card(c)).join('')+'</span></div>').join(''):'<p class="help">Jeszcze bez układu.</p>')+
                (red.length?'<p class="help">Czerwone trójki · '+red.length+'</p>':'')+'</div>';
        }).join('');
    }
    const last=makao && g.effect && g.effect!==g.note?'<p class="help">Ostatni komunikat · '+esc(g.effect)+'</p>':'';
    return '<section class="board"><h2>Na stole</h2>'+body+'<p class="status-note">'+esc(g.note)+'</p>'+last+'</section>';
}
function animateExtra(before,now,station,singleMove) {
    const g=now.game, old=before.game;
    if(g.discard!==old.discard && g.discard>=0 && singleMove && (now.mode==='makao' || before.phase==='canLay')) {
        const origin=now.mode==='makao'?g.lastPlayer:old.turn;
        if(origin>=0) revealCard(root.querySelector('.tv-discard .tv-face'),station(origin));
    }
    if(now.mode==='kanasta' && old.pileSize && !g.pileSize && singleMove) {
        flyBack(root.querySelector('.tv-discard'),station(old.turn));
    } else g.counts.forEach((n,i)=>{
        if(n>old.counts[i]) flyBack(root.querySelector('.tv-stock'),station(i));
    });
    if(now.mode==='kanasta' && singleMove && g.melds.reduce((n,m)=>n+m.cards.length,0)>old.melds.reduce((n,m)=>n+m.cards.length,0))
        cheer(root.querySelector('.can-books[data-val="'+canSide(old.turn)+'"] .book-chip'));
}
function extraRules() {
    if(state.mode==='makao') return '<p>Gracie od dwóch do czterech osób talią 52 kart bez jokerów. Każdy dostaje pięć kart. Na stół trafia karta niefunkcyjna. Rozdanie wygrywa pierwsza osoba bez kart, a mecz pierwsza z trzema wygranymi rozdaniami.</p>'+
        '<section><h3>Twój ruch</h3><p>Zagraj kartę pasującą kolorem lub wartością. Możesz dołożyć kilka kart jednej wartości. Zaznacz je w kolejności zagrania. Pierwsza musi pasować, a ostatnia zostaje na wierzchu. Gdy nie masz ruchu, dobierz jedną kartę. Jeśli pasuje, możesz od razu zagrać właśnie tę kartę albo zachować ją i zakończyć turę. Pozostałe odrzuty wracają po przetasowaniu do puli.</p></section>'+
        '<section><h3>Makao i ostatnie zagranie</h3><p>Gdy po zagraniu zostanie jedna karta, przycisk „Makao!” jednocześnie zagrywa karty i włącza zapowiedź. Po zwykłym zagraniu pozostali mogą nacisnąć „Stop Makao!” do chwili, gdy następny gracz wykona ruch. Tylko pierwsze zgłoszenie daje pięć kart. Automatyczny postój nie zamyka tego okna. Jeśli kolej od razu do Ciebie wróci, pozostali mają co najmniej trzy sekundy na reakcję. Ostatnią kartę lub całą grupę kończysz przyciskiem „Po makale!”. Ostatni as i walet kończą rozdanie od razu.</p></section>'+
        '<section><h3>Uśpienie</h3><p>Każda czwórka dodaje jedną kolejkę postoju. Masz czwórkę na ręce? Możesz odbić jedną lub kilkoma czwórkami albo wybrać „Śpię”. Gdy nie masz czwórki, gra od razu przypisuje Ci cały postój i lektor ogłasza liczbę kolejek. Pierwsza mija od razu, a kolejne są pomijane przy następnych obiegach. Podczas postoju nie dobierasz kart.</p></section>'+
        '<section><h3>Ataki</h3><p>Każda dwójka dodaje dwie karty do kary, a trójka trzy. Bronisz się tą samą wartością albo dwójką na trójkę lub trójką na dwójkę w tym samym kolorze. Król kier oznacza pięć kart do dobrania dla następnego gracza, a król pik dla poprzedniego. Atak królewski odbijasz tylko królem bojowym. W grupie króli po pięć kart dolicza każdy król bojowy. Kierunek wskazuje ostatni król bojowy. Króle karo i trefl są zwykłymi kartami. Przyjęcie ataku kończy turę. Gdy pula jest zbyt mała, dobierasz dostępne karty. Kara za brak Makao zawsze wynosi pięć kart, w razie potrzeby z dodatkowej talii.</p></section>'+
        '<section><h3>Żądania i dama</h3><p>As żąda koloru do czasu zagrania karty w tym kolorze. Kolejny as może zmienić kolor. Waletem możesz zażądać wartości od piątki do dziesiątki albo króla karo lub trefl. Żądanie wartości obowiązuje przez pełny obieg, łącznie z następną turą żądającego. Kolejny walet może je zmienić. Jeśli wybierzesz „Brak żądania”, walet odwoła także wcześniejsze żądanie. Następna osoba może wtedy dołożyć kartę według zwykłych zasad. Dama pasuje do każdej karty i na damę pasuje każda karta w zwykłym ruchu. Podczas ataku, uśpienia lub żądania obowiązuje odpowiedź na ten efekt.</p></section>';
    return '<p>Gracie dwiema taliami z czterema jokerami do 5000 pkt. Dwie osoby grają osobno. Przy trzech osobach gramy w wariant indywidualny do 5000 punktów. Przy czterech graczach parę tworzą miejsca 1 i 3 oraz 2 i 4. Partnerzy mają wspólne układy i wynik.</p>'+
        '<section><h3>Rozdanie i układy</h3><p>Przy dwóch osobach dostajecie po 15 kart, przy trzech po 13, a przy czterech po 11. Dobierasz 2 karty w grze na 2–3 osoby lub 1 w parach, wykładasz i na końcu odrzucasz jedną. Układ wymaga co najmniej trzech kart jednej wartości, w tym dwóch naturalnych. Dwójki i jokery zastępują karty, najwyżej trzy na układ. Siedem kart tworzy kanastę.</p>'+
        '<p>Otwarcie wymaga 15 pkt przy ujemnym wyniku, 50 poniżej 1500, 90 od 1500 i 120 od 3000. Kilka układów przygotuj przez „Odłóż układ”, a potem zatwierdź razem. Czerwone trójki odkładają się automatycznie. Czarne można wyłożyć przy zamykaniu.</p></section>'+
        '<section><h3>Wzięcie odkrytego stosu</h3><p>Grasz jego wierzch z dwiema pasującymi kartami. Po otwarciu, przy odmrożonym stosie, wystarczy pasujący gotowy układ lub karta naturalna i zastępcza. Przed otwarciem, przy karcie zastępczej w stosie lub początkowej czerwonej trójce potrzebujesz dwóch naturalnych. Wierzchnia czarna trójka lub karta zastępcza blokuje stos. Telefon pokazuje karty do wzięcia i pozwala przygotować dodatkowe układy do otwarcia.</p></section>'+
        '<section><h3>Zamknięcie i punkty</h3><p>Do zamknięcia potrzebujesz dwóch kanast przy dwóch graczach, a przy trzech lub czterech jednej. Czysta kanasta daje 500 pkt, mieszana 300, zamknięcie 100, a zamknięcie z ręki z własną kanastą 200. Czerwona trójka daje 100 pkt, wszystkie cztery 800. Bez otwarcia czerwone trójki są karą. Dodaj wartości wyłożonych kart i odejmij karty pozostałe na ręce. Joker jest wart 50, as i dwójka 20, od ósemki do króla 10, a pozostałe 5.</p></section>';
}
