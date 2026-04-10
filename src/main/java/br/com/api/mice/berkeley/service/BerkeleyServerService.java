package br.com.api.mice.berkeley.service;

import br.com.api.mice.berkeley.config.BerkeleyProperties;
import br.com.api.mice.berkeley.config.NodeProperties;
import br.com.api.mice.berkeley.dto.NodeSyncInfoDTO;
import br.com.api.mice.berkeley.dto.SyncResultDTO;
import br.com.api.mice.berkeley.entity.SyncLogEntity;
import br.com.api.mice.berkeley.repository.SyncLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BerkeleyServerService {

    private final BerkeleyProperties berkeleyProps;
    private final NodeProperties nodeProps;
    private final ClockService clockService;
    private final SyncLogRepository syncLogRepository;

    private static final int TCP_TIMEOUT_MS = 5000;

    private record ClienteSession(
            int nodeId,
            Socket socket,
            BufferedReader reader,
            PrintWriter writer,
            long diferencaMs
    ) {}

    public SyncResultDTO executarSincronizacao() {
        if (!berkeleyProps.isCoordinator()) {
            throw new IllegalStateException(
                    "Este nó não é o coordenador. Apenas o coordenador pode iniciar a sincronização.");
        }

        log.info("=== Iniciando Algoritmo de Berkeley ===");
        log.info("Coordenador: Nó {} | Tempo: {}ms | Offset: {}ms",
                nodeProps.getId(), clockService.getCurrentTimeMs(), clockService.getOffsetMs());

        LocalDateTime inicio = LocalDateTime.now();
        List<ClienteSession> sessions = new ArrayList<>();
        List<NodeSyncInfoDTO> resultados = new ArrayList<>();

        for (BerkeleyProperties.PeerNode peer : berkeleyProps.getPeers()) {
            log.info("--- PASSO 1: Conectando ao Nó {} em {}:{} ---",
                    peer.getId(), peer.getHost(), peer.getTcpPorta());
            try {
                Socket socket = new Socket(peer.getHost(), peer.getTcpPorta());
                socket.setSoTimeout(TCP_TIMEOUT_MS);

                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);

                long meuTempo = clockService.getCurrentTimeMs();
                writer.println("TIME_REQUEST:" + meuTempo);
                log.info("PASSO 1: TIME_REQUEST enviado para Nó {}: {}ms", peer.getId(), meuTempo);

                String resposta = reader.readLine();
                if (resposta == null || !resposta.startsWith("TIME_RESPONSE:")) {
                    log.warn("PASSO 2: Resposta inválida do Nó {}: {}", peer.getId(), resposta);
                    fecharSocket(socket);
                    resultados.add(NodeSyncInfoDTO.builder()
                            .nodeId(peer.getId()).sucesso(false)
                            .erro("Resposta inválida: " + resposta).build());
                    continue;
                }

                long diferenca = Long.parseLong(resposta.substring("TIME_RESPONSE:".length()));
                log.info("PASSO 2: TIME_RESPONSE do Nó {}: diferença={}ms ({})",
                        peer.getId(), diferenca, diferenca > 0 ? "adiantado" : diferenca < 0 ? "atrasado" : "sincronizado");

                sessions.add(new ClienteSession(peer.getId(), socket, reader, writer, diferenca));
                resultados.add(NodeSyncInfoDTO.builder()
                        .nodeId(peer.getId()).diferencaMs(diferenca).sucesso(true).build());

            } catch (IOException e) {
                log.error("Falha ao conectar ao Nó {} ({}:{}): {}",
                        peer.getId(), peer.getHost(), peer.getTcpPorta(), e.getMessage());
                resultados.add(NodeSyncInfoDTO.builder()
                        .nodeId(peer.getId()).sucesso(false).erro(e.getMessage()).build());
            }
        }

        long somaDiferencas = sessions.stream().mapToLong(ClienteSession::diferencaMs).sum();
        int totalNos = sessions.size() + 1;
        long mediaMs = totalNos > 0 ? somaDiferencas / totalNos : 0;

        log.info("--- PASSO 3: Média calculada ---");
        log.info("  Coordenador (Nó {}): diferença = 0ms (referência)", nodeProps.getId());
        sessions.forEach(s -> log.info("  Nó {}: diferença = {}ms", s.nodeId(), s.diferencaMs()));
        log.info("  Soma = {}ms | Total nós = {} | Média = {}ms", somaDiferencas, totalNos, mediaMs);

        log.info("--- PASSO 4: Enviando ajustes ---");
        for (ClienteSession session : sessions) {
            long ajuste = mediaMs - session.diferencaMs();

            NodeSyncInfoDTO noInfo = resultados.stream()
                    .filter(r -> r.getNodeId() == session.nodeId())
                    .findFirst().orElseThrow();
            noInfo.setAjusteMs(ajuste);

            log.info("Nó {}: ajuste = {} - {} = {}ms ({})",
                    session.nodeId(), mediaMs, session.diferencaMs(), ajuste,
                    ajuste > 0 ? "adiantar" : ajuste < 0 ? "atrasar" : "sem ajuste");

            try {
                session.writer().println("TIME_ADJUST:" + ajuste);

                String ack = session.reader().readLine();
                if ("ACK".equals(ack)) {
                    log.info("Nó {}: ACK recebido. Sincronização confirmada.", session.nodeId());
                } else {
                    log.warn("Nó {}: ACK inesperado: {}", session.nodeId(), ack);
                }
            } catch (IOException e) {
                log.error("Erro ao enviar ajuste para Nó {}: {}", session.nodeId(), e.getMessage());
                noInfo.setSucesso(false);
                noInfo.setErro("Falha ao enviar ajuste: " + e.getMessage());
            } finally {
                fecharSocket(session.socket());
            }
        }

        log.info("--- PASSO 5: Coordenador aplica ajuste próprio: {}ms ---", mediaMs);
        clockService.aplicarAjuste(mediaMs);

        long nosComSucesso = resultados.stream().filter(NodeSyncInfoDTO::isSucesso).count();
        int nosFalharam = resultados.size() - (int) nosComSucesso;

        String detalhes = resultados.stream()
                .map(n -> String.format("No%d:diff=%dms,ajuste=%dms,ok=%b",
                        n.getNodeId(), n.getDiferencaMs(), n.getAjusteMs(), n.isSucesso()))
                .collect(Collectors.joining("; "));

        syncLogRepository.save(SyncLogEntity.builder()
                .executadoEm(inicio)
                .coordenadorId(nodeProps.getId())
                .nosResponderam((int) nosComSucesso)
                .nosFalharam(nosFalharam)
                .mediaMs(mediaMs)
                .sucesso(nosComSucesso > 0)
                .detalhes(detalhes)
                .build());

        SyncResultDTO resultado = SyncResultDTO.builder()
                .iniciadoEm(inicio)
                .mediaMs(mediaMs)
                .nos(resultados)
                .nosResponderam((int) nosComSucesso)
                .nosFalharam(nosFalharam)
                .sucesso(nosComSucesso > 0)
                .build();

        log.info("=== Berkeley concluído: {} OK, {} falhas, média={}ms ===",
                nosComSucesso, nosFalharam, mediaMs);

        return resultado;
    }

    private void fecharSocket(Socket socket) {
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {}
    }
}
