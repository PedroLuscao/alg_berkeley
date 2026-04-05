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

    /**
     * Retorna o status atual do relógio e configuração deste nó.
     * Útil para verificar o offset antes e depois da sincronização.
     */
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

    /**
     * Dispara uma rodada de sincronização do Algoritmo de Berkeley.
     * Apenas o nó coordenador pode executar este endpoint.
     */
    @PostMapping("/sync")
    public ResponseEntity<?> sincronizar() {
        if (!berkeleyProps.isCoordinator()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "erro", "Este nó não é o coordenador.",
                    "nodeId", nodeProps.getId(),
                    "dica", "Chame POST /api/berkeley/sync no nó coordenador."
            ));
        }
        SyncResultDTO resultado = serverService.executarSincronizacao();
        return ResponseEntity.ok(resultado);
    }

    /**
     * Permite definir um offset manual no relógio (para simular drift em testes).
     * Exemplo: POST /api/berkeley/clock/offset com body {"offsetMs": 5000}
     */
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

    /**
     * Retorna o histórico das últimas sincronizações executadas por este nó.
     */
    @GetMapping("/historico")
    public ResponseEntity<List<SyncLogEntity>> historico() {
        return ResponseEntity.ok(syncLogRepository.findTop10ByOrderByExecutadoEmDesc());
    }
}
