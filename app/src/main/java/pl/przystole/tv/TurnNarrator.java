package pl.przystole.tv;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.TtsSpan;
import android.widget.Toast;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps rule announcements in move order, then names the player whose turn is current. */
final class TurnNarrator {
    private static final Locale POLISH = Locale.forLanguageTag("pl-PL");
    private static final Pattern HEART_WORD = Pattern.compile("\\bkier\\b", Pattern.CASE_INSENSITIVE);
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextToSpeech speech;
    private int generation;
    private long turnNumber;
    private String pendingName;
    private String activeCall;
    private final ArrayDeque<String> pendingCalls = new ArrayDeque<>();
    private long callNumber;
    interface GuideListener { void finished(int ticket, boolean spoken); }
    private String activeTurn, activeGuide, guideLine;
    private int guideTicket;
    private GuideListener guideListener;
    private boolean initialized, hasVoice, warned;
    private volatile String speakingId;
    private Consumer<Boolean> speakingListener = value -> {};

    TurnNarrator(Context context) { this.context = context.getApplicationContext(); }
    void setSpeakingListener(Consumer<Boolean> listener) { speakingListener = listener; }
    boolean isSpeaking() { return speakingId != null; }
    private void quiet() {
        if (speakingId != null) { speakingId = null; speakingListener.accept(false); }
    }

    void start() {
        int attempt = ++generation;
        // Some engines report failure before the constructor has returned.
        speech = new TextToSpeech(context, status -> main.post(() -> {
            if (attempt != generation || speech == null) return;
            initialized = true;
            hasVoice = status == TextToSpeech.SUCCESS && selectPolishVoice();
            if (hasVoice) {
                speech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    public void onStart(String id) {
                        main.post(() -> {
                            if (generation != attempt || id == null ||
                                    !(id.equals(activeCall) || id.equals(activeTurn) || id.equals(activeGuide))) return;
                            boolean alreadySpeaking = isSpeaking();
                            speakingId = id;
                            if (!alreadySpeaking) speakingListener.accept(true);
                        });
                    }
                    public void onDone(String id) { finished(attempt, id, true); }
                    public void onError(String id) { finished(attempt, id, false); }
                    public void onStop(String id, boolean interrupted) { finished(attempt, id, false); }
                });
                speech.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            }
            announce();
        }));
    }

    private static boolean localPolish(Voice voice) {
        if (voice == null || !POLISH.getLanguage().equals(voice.getLocale().getLanguage()) || voice.isNetworkConnectionRequired())
            return false;
        Set<String> features = voice.getFeatures();
        return features == null || !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED);
    }

    private boolean selectPolishVoice() {
        if (speech.setLanguage(POLISH) >= TextToSpeech.LANG_AVAILABLE && localPolish(speech.getVoice())) return true;
        Set<Voice> choices = speech.getVoices();
        Voice best = null;
        if (choices != null) for (Voice voice : choices) {
            if (localPolish(voice) && (best == null || voice.getQuality() > best.getQuality())) best = voice;
        }
        return best != null && speech.setVoice(best) == TextToSpeech.SUCCESS;
    }

    private void finished(int attempt, String id, boolean spoken) {
        if (id == null) return;
        main.post(() -> {
            if (generation != attempt) return;
            if (id.equals(speakingId)) quiet();
            if (id.equals(activeCall)) activeCall = null;
            else if (id.equals(activeTurn)) activeTurn = null;
            else if (id.equals(activeGuide)) finishGuide(spoken);
            else return;
            announce();
        });
    }
    void readGuide(int ticket, String text, GuideListener listener) {
        stopGuide();
        guideTicket = ticket; guideLine = text; guideListener = listener;
        if (speech == null || text == null || text.isEmpty() || text.length() > 900) finishGuide(false);
        else announce();
    }
    private void finishGuide(boolean spoken) {
        GuideListener listener = guideListener;
        activeGuide = guideLine = null; guideListener = null;
        if (listener != null) listener.finished(guideTicket, spoken);
    }
    void stopGuide() {
        boolean playing = activeGuide != null;
        if (playing && activeGuide.equals(speakingId)) quiet();
        activeGuide = guideLine = null; guideListener = null;
        if (playing && speech != null) speech.stop();
    }

    void turn(String name) { turn(name, false, null); }
    void turn(String name, boolean makao, String effect) {
        pendingName = name;
        turnNumber++;
        if (speech != null && (!initialized || hasVoice)) {
            if (makao) pendingCalls.addLast("Makao!");
            if (effect != null) pendingCalls.addLast(effect);
        }
        if (name == null && pendingCalls.isEmpty()) {
            if (hasVoice && activeCall == null && activeGuide == null) { activeTurn = null; quiet(); speech.stop(); }
        } else announce();
    }

    private boolean speak(String text, String id) {
        Matcher heart = HEART_WORD.matcher(text);
        CharSequence spoken = text;
        if (heart.find()) {
            SpannableStringBuilder words = new SpannableStringBuilder(text);
            do {
                int end = heart.end();
                // In Polish the same word followed by a full stop is also a job-title abbreviation.
                // Keep a pause between sentences even on voices which ignore TtsSpan.
                if (end < text.length() && text.charAt(end) == '.'
                        && (end + 1 == text.length() || !Character.isLetterOrDigit(text.codePointAt(end + 1)))) {
                    words.replace(end, end + 1, end + 1 == text.length() ? "" : "\n");
                }
                words.setSpan(new TtsSpan.TextBuilder("kier").build(), heart.start(), end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } while (heart.find());
            spoken = words;
        }
        return speech.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS;
    }

    private void announce() {
        if (!initialized || activeCall != null) return;
        // A live play interrupts this sentence; its text is kept to resume after the turn cue.
        if (!pendingCalls.isEmpty() || pendingName != null) activeGuide = null;
        while (hasVoice && !pendingCalls.isEmpty()) {
            activeTurn = null;
            activeCall = "makao-" + (++callNumber);
            if (speak(pendingCalls.removeFirst(), activeCall)) return;
            activeCall = null;
        }
        if (pendingName != null) {
            activeTurn = "turn-" + turnNumber;
            if (hasVoice && speak(pendingName + ", twoja kolej.", activeTurn)) { pendingName = null; return; }
            activeTurn = null;
            warn();
        }
        if (guideLine != null && activeTurn == null && activeGuide == null) {
            activeGuide = "guide-" + (++callNumber);
            if (!hasVoice || !speak(guideLine, activeGuide)) {
                finishGuide(false); warn();
            }
        }
    }
    private void warn() {
        if (warned) return;
        String message = hasVoice ? "Lektor nie może teraz odtworzyć zapowiedzi." :
            "Aby usłyszeć lektora, wybierz lub pobierz polski głos offline w ustawieniach syntezy mowy telewizora.";
        Toast.makeText(context, message, Toast.LENGTH_LONG).show(); warned = true;
    }

    void stop() {
        generation++;
        quiet();
        if (guideLine != null) finishGuide(false);
        activeTurn = null;
        pendingCalls.clear(); activeCall = null;
        initialized = hasVoice = warned = false;
        if (speech != null) {
            speech.stop();
            speech.shutdown();
            speech = null;
        }
    }
}
