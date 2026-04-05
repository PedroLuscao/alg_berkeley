package br.com.api.mice.berkeley.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Resultado completo de uma rodada de sincronização do algoritmo de Berkeley.
 */
@Data
@Builder
public class SyncResultDTO {

    /** Momento em que a sincronização foi iniciada. */
    private LocalDateTime iniciadoEm;

    /** Média calculada das diferenças de tempo de todos os nós (ms). */
    private long mediaMs;

    /** Detalhes de sincronização por nó. */
    private List<NodeSyncInfoDTO> nos;

    /** Quantidade de nós que responderam com sucesso. */
    private int nosResponderam;

    /** Quantidade de nós que falharam. */
    private int nosFalharam;

    /** Indica se a sincronização foi concluída com sucesso. */
    private boolean sucesso;
}
