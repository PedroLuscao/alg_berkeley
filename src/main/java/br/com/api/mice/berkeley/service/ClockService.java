package br.com.api.mice.berkeley.service;

import br.com.api.mice.berkeley.config.BerkeleyProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
public class ClockService {

    private volatile long offsetMs;

    public ClockService(BerkeleyProperties props) {
        this.offsetMs = props.getSimulatedOffsetMs();
        if (offsetMs != 0) {
            log.info("Relógio inicializado com offset simulado de {}ms ({})",
                    offsetMs, offsetMs > 0 ? "adiantado" : "atrasado");
        }
    }

    public long getCurrentTimeMs() {
        return System.currentTimeMillis() + offsetMs;
    }

    public long getOffsetMs() {
        return offsetMs;
    }

    public synchronized void aplicarAjuste(long ajusteMs) {
        long antesMs = this.offsetMs;
        this.offsetMs += ajusteMs;
        log.info("Ajuste aplicado: {}ms | Offset: {}ms → {}ms | Relógio: {}",
                ajusteMs, antesMs, this.offsetMs, formatarTempo(getCurrentTimeMs()));
    }

    public synchronized void setOffsetMs(long novoOffset) {
        this.offsetMs = novoOffset;
        log.info("Offset definido para {}ms | Relógio: {}", novoOffset, formatarTempo(getCurrentTimeMs()));
    }

    public String formatarTempo(long epochMs) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"));
    }
}
