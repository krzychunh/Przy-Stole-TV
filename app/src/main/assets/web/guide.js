'use strict';

const guideNames=['Pik','Kier','Karo','Trefl'];
let guideSeat=-1, guideLines=[], guideIndex=0, guideTicket=0, guideError='';

function loadGuide() {
    let stored=null;
    try { stored=localStorage.getItem('stol-guide'); } catch (_) {}
    guideSeat=stored===null?0:/^[0-3]$/.test(stored)?Number(stored):-1;
}
function companionView() { return '<div class="companion-view" data-companion-view aria-hidden="true"></div>'; }
function companionStation() {
    return '<aside class="companion-station tone-'+guideSeat+'" aria-label="Prowadzący '+guideNames[guideSeat]+'">'+
        companionView()+'<div class="companion-caption"><small>Prowadzący</small><strong>'+guideNames[guideSeat]+'</strong></div></aside>';
}
function syncCompanion() {
    if(!host || !state || !window.tableCompanion)return;
    const surface=panel==='guide'?overlay:panel?null:root;
    const slot=surface && guideSeat>=0?surface.querySelector('[data-companion-view]'):null;
    window.tableCompanion.sync(slot,guideSeat,state);
}
function guideButton() {
    if(guideSeat<0) return btn('guide','Dodaj prowadzącego');
    return btn('guide','<span class="portrait" aria-hidden="true"></span>Prowadzący · '+guideNames[guideSeat],
        'minor guide-button tone-'+guideSeat+(guideLines.length?' speaking':''));
}
function guidePanel() {
    const choices=guideNames.map((name,i)=>'<button type="button" class="guide-choice tone-'+i+
        '" data-act="chooseGuide" data-val="'+i+'" aria-pressed="'+(guideSeat===i)+'">'+portrait+'<strong>'+name+'</strong></button>').join('');
    let body='<p>Wybierz postać 3D, która będzie z Wami przy stole i przeczyta zasady gry.</p><div class="guide-choices">'+choices+'</div>';
    if(guideSeat<0) return body;
    const reading=guideLines.length>0;
    body+='<div class="guide-speaker tone-'+guideSeat+(reading?' speaking':'')+'">'+companionView()+
        '<div><strong>'+guideNames[guideSeat]+'</strong><p aria-live="polite">'+esc(guideError || (reading?guideLines[guideIndex]:'Zasady gry · '+modes[state.mode]))+'</p></div></div>';
    return body+'<div class="actions">'+(reading?btn('stopGuide','Zatrzymaj czytanie','primary'):
        btn('readGuide','Czytaj zasady · '+modes[state.mode],'primary'))+btn('removeGuide','Usuń prowadzącego')+'</div>';
}
function refreshGuide() {
    if(!host || !state) return;
    if(panel==='guide') showPanel('guide',false);
    const toolbar=root.querySelector('[data-act=guide]');
    if(toolbar) {
        const wasFocused=document.activeElement===toolbar;
        toolbar.outerHTML=guideButton();
        if(wasFocused) focusBy(root,'guide|');
    }
}
function stopGuideReading() {
    guideTicket++; guideLines=[]; guideIndex=0; guideError='';
    if(window.PrzyStoleVoice) window.PrzyStoleVoice.stop();
}
function nextGuideLine() {
    if(!window.PrzyStoleVoice) { window.onGuideSpeech(guideTicket,false); return; }
    window.PrzyStoleVoice.read(guideTicket,guideLines[guideIndex]);
}
window.onGuideSpeech=function(ticket,spoken) {
    if(ticket!==guideTicket || !guideLines.length) return;
    if(!spoken) {
        guideLines=[];
        guideError='Czytanie przerwane. Sprawdź polski głos offline w ustawieniach syntezy mowy TV.';
    } else if(++guideIndex<guideLines.length) { guideTicket++; nextGuideLine(); }
    else { guideLines=[]; guideError='Koniec zasad.'; }
    refreshGuide();
};
function startGuideReading() {
    stopGuideReading();
    const source=document.createElement('div'); source.innerHTML=rules();
    const intro='Tu '+guideNames[guideSeat]+'. Gramy w '+({remik:'remika',tysiac:'tysiąca',makao:'makao',kanasta:'kanastę'})[state.mode]+'.';
    guideLines=[intro];
    for(const element of source.querySelectorAll('h3,p')) {
        const text=element.textContent.trim();
        if(element.tagName==='H3') guideLines.push(text+'.');
        else guideLines.push(...(text.match(/[^.!?]+[.!?]+[”»]?|[^.!?]+$/g)||[text]).map(s=>s.trim()).filter(Boolean));
    }
    nextGuideLine(); refreshGuide();
}
function guideClick(action,val) {
    if(action==='guide') { showPanel('guide'); return true; }
    if(action==='chooseGuide' || action==='removeGuide') {
        stopGuideReading();
        guideSeat=action==='removeGuide'?-1:Number(val);
        writeStore('localStorage','stol-guide',guideSeat<0?'':String(guideSeat));
        render(); return true;
    }
    if(action==='readGuide' && guideSeat>=0) { startGuideReading(); focusBy(overlay,'stopGuide|'); return true; }
    if(action==='stopGuide') { stopGuideReading(); refreshGuide(); focusBy(overlay,'readGuide|'); return true; }
    return false;
}
