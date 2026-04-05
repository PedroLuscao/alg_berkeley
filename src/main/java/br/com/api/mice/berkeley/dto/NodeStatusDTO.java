package br.com.api.mice.berkeley.dto;

import lombok.Builder;
import lombok.Data;

/**
 * Status atual do nó (retornado pelo endpoint /status).
 */
@Data
@Builder
public class NodeStatusDTO {

    private int nodeId;
    private String host;
    private int porta;
    private int tcpPorta;
    private boolean coordenador;

    /** Tempo atual do relógio deste nó (epoch ms, com offset aplicado). */
    private long relogioAtualMs;

    /** Offset atualmente aplicado ao relógio (ms). */
    private long offsetAtualMs;

    /** Tempo atual formatado para legibilidade. */
    private String relogioAtualFormatado;
}
