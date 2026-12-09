package com.rodrigopdq.desviabomba;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Modelo de uma partida, no mesmo formato do JSON do WebService.
 *
 * Exemplo do JSON recebido no GET:
 * {"id": 1, "jogador": "Rodrigo", "grupo": "desvia_bomba_rodrigopdq",
 *  "data": "2026-12-09", "pontuacao": 150, "duracao": 30}
 */
public class Jogada {

    private int id;
    private String jogador;
    private String grupo;
    private String data;        // formato yyyy-MM-dd
    private int pontuacao;
    private int duracao;        // em segundos
    private boolean novoRecorde;

    public Jogada(String jogador, String grupo, String data, int pontuacao, int duracao, boolean novoRecorde) {
        this.jogador = jogador;
        this.grupo = grupo;
        this.data = data;
        this.pontuacao = pontuacao;
        this.duracao = duracao;
        this.novoRecorde = novoRecorde;
    }

    private Jogada() {
    }

    /** Converte um objeto do array "jogadas" (resposta do GET) em Jogada. */
    public static Jogada fromJson(JSONObject json) {
        Jogada j = new Jogada();
        j.id = json.optInt("id", 0);
        j.jogador = json.optString("jogador", "?");
        j.grupo = json.optString("grupo", "");
        j.data = json.optString("data", "");
        j.pontuacao = json.optInt("pontuacao", 0);
        j.duracao = json.optInt("duracao", 0);
        j.novoRecorde = json.optBoolean("novo_recorde", false);
        return j;
    }

    /** Monta o corpo JSON enviado no POST. */
    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("jogador", jogador);
        json.put("grupo", grupo);
        json.put("data", data);
        json.put("pontuacao", pontuacao);
        json.put("duracao", duracao);
        json.put("novo_recorde", novoRecorde);
        return json;
    }

    /** Converte "2026-12-09" em "09/12/2026" para exibir na lista. */
    public String getDataFormatada() {
        if (data == null) return "";
        String[] partes = data.split("-");
        if (partes.length == 3) {
            // o servidor pode devolver "2026-12-09 10:30:00"; pega só o dia
            String dia = partes[2].length() > 2 ? partes[2].substring(0, 2) : partes[2];
            return dia + "/" + partes[1] + "/" + partes[0];
        }
        return data;
    }

    public int getId() { return id; }
    public String getJogador() { return jogador; }
    public String getGrupo() { return grupo; }
    public String getData() { return data; }
    public int getPontuacao() { return pontuacao; }
    public int getDuracao() { return duracao; }
    public boolean isNovoRecorde() { return novoRecorde; }
}
