package com.rodrigopdq.desviabomba;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistência local com SharedPreferences.
 * Guarda o recorde (maior pontuação) e o último apelido usado.
 * Os dados continuam salvos depois que o app é fechado.
 */
public class RecordeManager {

    private static final String ARQUIVO = "desvia_bomba_prefs";
    private static final String CHAVE_RECORDE = "recorde";
    private static final String CHAVE_APELIDO = "apelido";

    private final SharedPreferences prefs;

    public RecordeManager(Context context) {
        prefs = context.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE);
    }

    public int getRecorde() {
        return prefs.getInt(CHAVE_RECORDE, 0);
    }

    /**
     * Atualiza o recorde se a pontuação for maior que a atual.
     * @return true se foi um novo recorde
     */
    public boolean atualizarSeMaior(int pontuacao) {
        if (pontuacao > getRecorde()) {
            prefs.edit().putInt(CHAVE_RECORDE, pontuacao).apply();
            return true;
        }
        return false;
    }

    public String getApelido() {
        return prefs.getString(CHAVE_APELIDO, "");
    }

    public void salvarApelido(String apelido) {
        prefs.edit().putString(CHAVE_APELIDO, apelido).apply();
    }
}
