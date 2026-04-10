package br.com.api.mice.berkeley.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class NodeSyncInfoDTO {

    private int nodeId;

    private long diferencaMs;

    private long ajusteMs;

    private boolean sucesso;

    private String erro;
}
