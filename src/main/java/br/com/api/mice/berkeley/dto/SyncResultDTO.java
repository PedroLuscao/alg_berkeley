package br.com.api.mice.berkeley.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;


@Data
@Builder
public class SyncResultDTO {

    private LocalDateTime iniciadoEm;

    private long mediaMs;

    private List<NodeSyncInfoDTO> nos;

    private int nosResponderam;

    private int nosFalharam;

    private boolean sucesso;
}
