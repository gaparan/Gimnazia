package com.example.gimnazia;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.widget.Toast;

import java.util.ArrayList;

final class VoiceCommandListener implements RecognitionListener {

    private static final long RESTART_DELAY_MS = 450L;
    private static final long ERROR_DELAY_MS = 900L;
    private static final long BUSY_DELAY_MS = 1400L;

    private final Context context;
    private final Runnable onCommand;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private SpeechRecognizer recognizer;
    private boolean active;
    private boolean busy;
    private boolean onDevice;
    private boolean permissionToastShown;

    VoiceCommandListener(Context context, Runnable onCommand) {
        this.context = context.getApplicationContext();
        this.onCommand = onCommand;
    }

    static boolean isAvailable(Context context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            return true;
        }
        return Build.VERSION.SDK_INT >= 31
                && SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
    }

    boolean start() {
        if (active) {
            return true;
        }
        if (!isAvailable(context)) {
            return false;
        }
        active = true;
        startRecognition();
        return active;
    }

    void stop() {
        active = false;
        busy = false;
        handler.removeCallbacksAndMessages(null);
        destroyRecognizer();
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try {
                recognizer.cancel();
                recognizer.destroy();
            } catch (Exception ignored) {
            }
            recognizer = null;
        }
    }

    private void startRecognition() {
        if (!active || busy) {
            return;
        }
        try {
            if (recognizer == null) {
                if (SpeechRecognizer.isRecognitionAvailable(context)) {
                    onDevice = false;
                    recognizer = SpeechRecognizer.createSpeechRecognizer(context);
                } else if (Build.VERSION.SDK_INT >= 31
                        && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    onDevice = true;
                    recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
                } else {
                    active = false;
                    return;
                }
                if (recognizer == null) {
                    active = false;
                    return;
                }
                recognizer.setRecognitionListener(this);
            }
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU");
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU");
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, onDevice);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 600L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    500L);
            intent.putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    650L);
            busy = true;
            recognizer.startListening(intent);
        } catch (Exception e) {
            busy = false;
            scheduleRestart(ERROR_DELAY_MS);
        }
    }

    private void scheduleRestart(long delayMs) {
        if (!active) {
            return;
        }
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                startRecognition();
            }
        }, delayMs);
    }

    private void check(Bundle bundle) {
        if (!active || bundle == null) {
            return;
        }
        ArrayList<String> results =
                bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (results == null) {
            return;
        }
        String command = VoiceSettings.getCommand(context);
        for (String result : results) {
            if (VoiceSettings.matches(result, command)) {
                active = false;
                busy = false;
                handler.removeCallbacksAndMessages(null);
                onCommand.run();
                return;
            }
        }
    }

    @Override
    public void onReadyForSpeech(Bundle params) {
        busy = true;
    }

    @Override
    public void onBeginningOfSpeech() {
    }

    @Override
    public void onRmsChanged(float rmsdB) {
    }

    @Override
    public void onBufferReceived(byte[] buffer) {
    }

    @Override
    public void onEndOfSpeech() {
    }

    @Override
    public void onError(int error) {
        busy = false;
        if (!active) {
            return;
        }
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            active = false;
            if (!permissionToastShown) {
                permissionToastShown = true;
                Toast.makeText(context, "Нет доступа к микрофону",
                        Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (!onDevice && Build.VERSION.SDK_INT >= 31
                && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
                && (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                || error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED
                || error == SpeechRecognizer.ERROR_NETWORK
                || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT)) {
            destroyRecognizer();
            onDevice = true;
            busy = false;
            scheduleRestart(RESTART_DELAY_MS);
            return;
        }
        long delay = error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                ? BUSY_DELAY_MS : ERROR_DELAY_MS;
        scheduleRestart(delay);
    }

    @Override
    public void onResults(Bundle results) {
        busy = false;
        check(results);
        if (active) {
            scheduleRestart(RESTART_DELAY_MS);
        }
    }

    @Override
    public void onPartialResults(Bundle partialResults) {
        check(partialResults);
    }

    @Override
    public void onEvent(int eventType, Bundle params) {
    }
}
