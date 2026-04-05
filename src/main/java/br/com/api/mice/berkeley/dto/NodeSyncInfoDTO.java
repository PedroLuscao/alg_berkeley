package br.com.api.mice.berkeley.dto;

import lombok.Builder;
import lombok.Data;

/**
 * Informações de sincronização de um nó individual durante uma rodada do algoritmo de Berkeley.
 */
@Data
@Builder
public class NodeSyncInfoDTO {

    /** ID do nó. */
    private int nodeId;

    /** Diferença de tempo reportada pelo nó em relação ao coordenador (ms). */
    private long diferencaMs;

    /** Ajuste enviado pelo coordenador para este nó (ms). */
    private long ajusteMs;

    /** Indica se o nó respondeu com sucesso. */
    private boolean sucesso;

    /** Mensagem de erro, se houver. */
    private String erro;
}
