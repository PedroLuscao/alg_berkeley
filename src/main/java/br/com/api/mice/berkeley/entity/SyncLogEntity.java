package br.com.api.mice.berkeley.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "sync_log")
public class SyncLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime executadoEm;

    @Column(nullable = false)
    private int coordenadorId;

    @Column(nullable = false)
    private int nosResponderam;

    @Column(nullable = false)
    private int nosFalharam;

    @Column(nullable = false)
    private long mediaMs;

    @Column(nullable = false)
    private boolean sucesso;

    @Column(length = 2000)
    private String detalhes;
}
