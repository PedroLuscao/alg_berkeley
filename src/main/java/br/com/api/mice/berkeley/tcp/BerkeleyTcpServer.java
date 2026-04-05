package br.com.api.mice.berkeley.tcp;

import br.com.api.mice.berkeley.config.NodeProperties;
import br.com.api.mice.berkeley.service.ClockService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;

/**
 * Servidor TCP que cada nó (cliente) executa para receber mensagens do coordenador.
 *
 * Protocolo (linha a linha via TCP):
 *   Coordenador → Cliente:  TIME_REQUEST:{tempoCoordernador}
 *   Cliente → Coordenador:  TIME_RESPONSE:{diferencaMs}   (tempoCliente - tempoCoordenador)
 *   Coordenador → Cliente:  TIME_ADJUST:{ajusteMs}
 *   Cliente → Coordenador:  ACK
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BerkeleyTcpServer {

    private final NodeProperties nodeProps;
    private final ClockService clockService;

    private ServerSocket serverSocket;
    private Thread listenerThread;
    private volatile boolean running = false;

    @PostConstruct
    public void start() {
        int port = nodeProps.getTcpPorta();
        try {
            serverSocket = new ServerSocket(port);
            running = true;
            listenerThread = new Thread(this::acceptLoop, "berkeley-tcp-server");
            listenerThread.setDaemon(true);
            listenerThread.start();
            log.info("Servidor TCP Berkeley iniciado na porta {}", port);
        } catch (IOException e) {
            log.error("Falha ao iniciar servidor TCP na porta {}: {}", port, e.getMessage());
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                Thread handler = new Thread(
                        () -> handleConnection(clientSocket),
                        "berkeley-tcp-handler-" + clientSocket.getPort()
                );
                handler.setDaemon(true);
                handler.start();
            } catch (SocketException e) {
                if (running) {
                    log.warn("ServerSocket fechado inesperadamente: {}", e.getMessage());
                }
            } catch (IOException e) {
                if (running) {
                    log.error("Erro ao aceitar conexão TCP: {}", e.getMessage());
                }
            }
        }
    }

    /**
     * Trata uma conexão do coordenador executando o protocolo Berkeley (lado cliente):
     *
     * 1. Lê TIME_REQUEST:{tempoCoordenador}
     * 2. Calcula diferença: diff = meuTempo - tempoCoordenador
     * 3. Responde TIME_RESPONSE:{diff}
     * 4. Lê TIME_ADJUST:{ajusteMs}
     * 5. Aplica ajuste ao relógio local
     * 6. Responde ACK
     */
    private void handleConnection(Socket socket) {
        String coordenadorAddr = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
        log.info("Conexão recebida do coordenador: {}", coordenadorAddr);

        try (
                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter writer = new PrintWriter(socket.getOutputStream(), true)
        ) {
            // Passo 1: receber pedido de tempo
            String linha = reader.readLine();
            if (linha == null || !linha.startsWith("TIME_REQUEST:")) {
                log.warn("Mensagem inesperada do coordenador: {}", linha);
                return;
            }

            long tempoCoordenador = Long.parseLong(linha.substring("TIME_REQUEST:".length()));
            long meuTempo = clockService.getCurrentTimeMs();
            long diferenca = meuTempo - tempoCoordenador;

            log.info("TIME_REQUEST recebido | Tempo coordenador: {}ms | Meu tempo: {}ms | Diferença: {}ms",
                    tempoCoordenador, meuTempo, diferenca);

            // Passo 2: responder com a diferença
            writer.println("TIME_RESPONSE:" + diferenca);

            // Passo 3: receber ajuste calculado pelo coordenador
            String ajusteLinha = reader.readLine();
            if (ajusteLinha == null || !ajusteLinha.startsWith("TIME_ADJUST:")) {
                log.warn("Mensagem de ajuste inesperada: {}", ajusteLinha);
                return;
            }

            long ajusteMs = Long.parseLong(ajusteLinha.substring("TIME_ADJUST:".length()));
            log.info("TIME_ADJUST recebido: {}ms", ajusteMs);

            // Passo 4: aplicar ajuste ao relógio
            clockService.aplicarAjuste(ajusteMs);

            // Passo 5: confirmar recebimento
            writer.println("ACK");
            log.info("Sincronização com coordenador concluída. ACK enviado.");

        } catch (IOException e) {
            log.error("Erro na comunicação TCP com coordenador {}: {}", coordenadorAddr, e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    @PreDestroy
    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            log.warn("Erro ao fechar servidor TCP: {}", e.getMessage());
        }
    }
}
