package br.com.api.mice.berkeley.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "berkeley")
public class BerkeleyProperties {

    private boolean coordinator = false;

    private long syncIntervalMs = 0;

    private long simulatedOffsetMs = 0;

    private List<PeerNode> peers = new ArrayList<>();

    @Data
    public static class PeerNode {
        private int id;
        private String host;
        private int tcpPorta;
    }
}
