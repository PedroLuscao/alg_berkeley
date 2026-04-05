package br.com.api.mice.berkeley;

import br.com.api.mice.berkeley.service.ClockService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AlgBerkeleyApplicationTests {

    @Autowired
    private ClockService clockService;

    @Test
    void contextLoads() {
    }

    @Test
    void clockServiceAplicaAjusteCorretamente() {
        // Garante que offset inicial é 0 (sem simulação)
        clockService.setOffsetMs(0);
        long antes = clockService.getCurrentTimeMs();

        // Aplica ajuste de +1000ms (adianta 1 segundo)
        clockService.aplicarAjuste(1000);

        long depois = clockService.getCurrentTimeMs();
        assertThat(depois).isGreaterThanOrEqualTo(antes + 1000);
        assertThat(clockService.getOffsetMs()).isEqualTo(1000);

        // Aplica ajuste de -500ms (atrasa 0.5 segundo)
        clockService.aplicarAjuste(-500);
        assertThat(clockService.getOffsetMs()).isEqualTo(500);

        // Resetar para não afetar outros testes
        clockService.setOffsetMs(0);
    }

    @Test
    void clockServiceSetOffsetAbsoluto() {
        clockService.setOffsetMs(3000);
        assertThat(clockService.getOffsetMs()).isEqualTo(3000);
        clockService.setOffsetMs(0);
    }
}
