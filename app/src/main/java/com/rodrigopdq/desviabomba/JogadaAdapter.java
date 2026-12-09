package com.rodrigopdq.desviabomba;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter do RecyclerView do Histórico de Jogadas.
 * Destaca com ouro/prata/bronze as 3 maiores pontuações da lista exibida.
 */
public class JogadaAdapter extends RecyclerView.Adapter<JogadaAdapter.ViewHolder> {

    private final List<Jogada> jogadas = new ArrayList<>();
    // posição na lista -> colocação no pódio (1, 2 ou 3)
    private final Map<Integer, Integer> podio = new HashMap<>();

    public void setJogadas(List<Jogada> novas) {
        jogadas.clear();
        jogadas.addAll(novas);
        calcularPodio();
        notifyDataSetChanged();
    }

    /** Descobre quais itens da lista atual são as 3 maiores pontuações. */
    private void calcularPodio() {
        podio.clear();
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < jogadas.size(); i++) indices.add(i);

        // ordena os índices por pontuação (maior primeiro); empate: quem aparece antes
        Collections.sort(indices, (a, b) -> {
            int cmp = Integer.compare(jogadas.get(b).getPontuacao(), jogadas.get(a).getPontuacao());
            return cmp != 0 ? cmp : Integer.compare(a, b);
        });

        for (int i = 0; i < Math.min(3, indices.size()); i++) {
            podio.put(indices.get(i), i + 1);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_jogada, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        Jogada j = jogadas.get(position);
        View item = h.itemView;

        h.tvJogador.setText(j.getJogador());
        h.tvDetalhes.setText(j.getDataFormatada() + "  •  " + j.getDuracao() + "s");
        h.tvPontuacao.setText(j.getPontuacao() + " pts");

        Integer colocacao = podio.get(position);
        int corFundo;
        int corTexto;
        String marcador;

        if (colocacao != null && colocacao == 1) {
            marcador = "🥇";
            corFundo = ContextCompat.getColor(item.getContext(), R.color.ouro);
            corTexto = ContextCompat.getColor(item.getContext(), R.color.texto_escuro);
        } else if (colocacao != null && colocacao == 2) {
            marcador = "🥈";
            corFundo = ContextCompat.getColor(item.getContext(), R.color.prata);
            corTexto = ContextCompat.getColor(item.getContext(), R.color.texto_escuro);
        } else if (colocacao != null && colocacao == 3) {
            marcador = "🥉";
            corFundo = ContextCompat.getColor(item.getContext(), R.color.bronze);
            corTexto = ContextCompat.getColor(item.getContext(), R.color.texto_escuro);
        } else {
            marcador = (position + 1) + "º";
            corFundo = ContextCompat.getColor(item.getContext(), R.color.fundo_card);
            corTexto = ContextCompat.getColor(item.getContext(), R.color.branco);
        }

        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(corFundo);
        fundo.setCornerRadius(16 * item.getResources().getDisplayMetrics().density);
        item.setBackground(fundo);

        h.tvPosicao.setText(marcador);
        h.tvPosicao.setTextColor(corTexto);
        h.tvJogador.setTextColor(corTexto);
        h.tvPontuacao.setTextColor(colocacao != null ? corTexto
                : ContextCompat.getColor(item.getContext(), R.color.ouro));
        h.tvDetalhes.setTextColor(colocacao != null ? corTexto
                : ContextCompat.getColor(item.getContext(), R.color.texto_secundario));
    }

    @Override
    public int getItemCount() {
        return jogadas.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvPosicao, tvJogador, tvDetalhes, tvPontuacao;

        ViewHolder(@NonNull View v) {
            super(v);
            tvPosicao = v.findViewById(R.id.tvPosicao);
            tvJogador = v.findViewById(R.id.tvJogador);
            tvDetalhes = v.findViewById(R.id.tvDetalhes);
            tvPontuacao = v.findViewById(R.id.tvPontuacao);
        }
    }
}
