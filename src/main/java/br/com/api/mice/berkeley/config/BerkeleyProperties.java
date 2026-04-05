package br.com.api.mice.berkeley.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "berkeley")
public class BerkeleyProperties {

    /** Se true, este nó age como coordenador (inicia a sincronização). */
    private boolean isCoordinator = false;

    /** Intervalo de sincronização automática em milissegundos. 0 = desativado. */
    private long syncIntervalMs = 0;

    /** Offset simulado inicial em ms para fins de teste (simula relógio adiantado/atrasado). */
    private long simulatedOffsetMs = 0;

    /** Lista de nós clientes conhecidos pelo coordenador. */
    private List<PeerNode> peers = new ArrayList<>();

    @Data
    public static class PeerNode {
        private int id;
        private String host;
        private int tcpPorta;
    }
}
