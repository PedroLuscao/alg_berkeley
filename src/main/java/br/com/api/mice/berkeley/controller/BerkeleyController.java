package br.com.api.mice.berkeley.controller;

import br.com.api.mice.berkeley.config.BerkeleyProperties;
import br.com.api.mice.berkeley.config.NodeProperties;
import br.com.api.mice.berkeley.dto.NodeStatusDTO;
import br.com.api.mice.berkeley.dto.SyncResultDTO;
import br.com.api.mice.berkeley.entity.SyncLogEntity;
import br.com.api.mice.berkeley.repository.SyncLogRepository;
import br.com.api.mice.berkeley.service.BerkeleyServerService;
import br.com.api.mice.berkeley.service.ClockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/berkeley")
@RequiredArgsConstructor
public class BerkeleyController {

    private final NodeProperties nodeProps;
    private final BerkeleyProperties berkeleyProps;
    private final ClockService clockService;
    private final BerkeleyServerService serverService;
    private final SyncLogRepository syncLogRepository;

    @GetMapping("/status")
    public ResponseEntity<NodeStatusDTO> status() {
        long tempoAtual = clockService.getCurrentTimeMs();
        return ResponseEntity.ok(NodeStatusDTO.builder()
                .nodeId(nodeProps.getId())
                .host(nodeProps.getHost())
                .porta(nodeProps.getPorta())
                .tcpPorta(nodeProps.getTcpPorta())
                .coordenador(berkeleyProps.isCoordinator())
                .relogioAtualMs(tempoAtual)
                .offsetAtualMs(clockService.getOffsetMs())
                .relogioAtualFormatado(clockService.formatarTempo(tempoAtual))
                .build());
    }

    @PostMapping("/sync")
    public ResponseEntity<?> sincronizar() {
        if (!berkeleyProps.isCoordinator()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "erro", "Este nó não é o coordenador.",
                    "nodeId", nodeProps.getId()
            ));
        }
        SyncResultDTO resultado = serverService.executarSincronizacao();
        return ResponseEntity.ok(resultado);
    }

    @PostMapping("/clock/offset")
    public ResponseEntity<NodeStatusDTO> definirOffset(@RequestBody Map<String, Long> body) {
        long novoOffset = body.getOrDefault("offsetMs", 0L);
        clockService.setOffsetMs(novoOffset);
        long tempoAtual = clockService.getCurrentTimeMs();
        return ResponseEntity.ok(NodeStatusDTO.builder()
                .nodeId(nodeProps.getId())
                .relogioAtualMs(tempoAtual)
                .offsetAtualMs(clockService.getOffsetMs())
                .relogioAtualFormatado(clockService.formatarTempo(tempoAtual))
                .build());
    }

    @GetMapping("/historico")
    public ResponseEntity<List<SyncLogEntity>> historico() {
        return ResponseEntity.ok(syncLogRepository.findTop10ByOrderByExecutadoEmDesc());
    }
}
