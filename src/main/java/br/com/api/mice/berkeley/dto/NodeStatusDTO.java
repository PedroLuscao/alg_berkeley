package br.com.api.mice.berkeley.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class NodeStatusDTO {

    private int nodeId;
    private String host;
    private int porta;
    private int tcpPorta;
    private boolean coordenador;

    private long relogioAtualMs;

    private long offsetAtualMs;

    private String relogioAtualFormatado;
}
