package br.com.api.mice.berkeley.service;

import br.com.api.mice.berkeley.config.BerkeleyProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Gerencia o relógio lógico deste nó.
 *
 * Em um sistema real, o ajuste seria feito no relógio do SO (adjtimex/adjtime no Linux).
 * Aqui, usamos um offset em memória para simular o comportamento sem precisar de privilégios de root.
 *
 * Isso permite que cada instância da aplicação simule um relógio com drift diferente,
 * demonstrando o funcionamento correto do algoritmo de Berkeley.
 */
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

    /**
     * Retorna o tempo atual deste nó em milissegundos (epoch), com offset aplicado.
     */
    public long getCurrentTimeMs() {
        return System.currentTimeMillis() + offsetMs;
    }

    /**
     * Retorna o offset atual aplicado ao relógio.
     */
    public long getOffsetMs() {
        return offsetMs;
    }

    /**
     * Aplica um ajuste ao relógio deste nó.
     * Um valor positivo adianta o relógio; negativo, atrasa.
     *
     * @param ajusteMs ajuste em milissegundos a ser aplicado
     */
    public synchronized void aplicarAjuste(long ajusteMs) {
        long antesMs = this.offsetMs;
        this.offsetMs += ajusteMs;
        log.info("Ajuste aplicado: {}ms | Offset: {}ms → {}ms | Relógio: {}",
                ajusteMs, antesMs, this.offsetMs, formatarTempo(getCurrentTimeMs()));
    }

    /**
     * Define um offset absoluto (útil para testes).
     */
    public synchronized void setOffsetMs(long novoOffset) {
        this.offsetMs = novoOffset;
        log.info("Offset definido para {}ms | Relógio: {}", novoOffset, formatarTempo(getCurrentTimeMs()));
    }

    public String formatarTempo(long epochMs) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"));
    }
}
