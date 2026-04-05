package br.com.api.mice.berkeley.repository;

import br.com.api.mice.berkeley.entity.SyncLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SyncLogRepository extends JpaRepository<SyncLogEntity, Long> {

    List<SyncLogEntity> findTop10ByOrderByExecutadoEmDesc();
}
