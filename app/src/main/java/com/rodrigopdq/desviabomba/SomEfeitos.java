package com.rodrigopdq.desviabomba;

import android.media.AudioManager;
import android.media.ToneGenerator;

/**
 * Efeitos sonoros simples usando ToneGenerator (não precisa de arquivos de áudio).
 */
public class SomEfeitos {

    private ToneGenerator tone;

    public SomEfeitos() {
        try {
            tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 70);
        } catch (RuntimeException e) {
            tone = null; // alguns emuladores não suportam; o jogo segue sem som
        }
    }

    public void acerto() {
        tocar(ToneGenerator.TONE_PROP_BEEP, 80);
    }

    public void bomba() {
        tocar(ToneGenerator.TONE_SUP_ERROR, 300);
    }

    public void erro() {
        tocar(ToneGenerator.TONE_PROP_NACK, 120);
    }

    public void fim() {
        tocar(ToneGenerator.TONE_PROP_ACK, 400);
    }

    private void tocar(int tipo, int duracaoMs) {
        if (tone != null) {
            try {
                tone.startTone(tipo, duracaoMs);
            } catch (RuntimeException ignorado) {
            }
        }
    }

    public void liberar() {
        if (tone != null) {
            tone.release();
            tone = null;
        }
    }
}
