package br.com.api.mice.berkeley.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "node")
public class NodeProperties {

    private int id;
    private String host;
    private int porta;
    private int tcpPorta;
}
