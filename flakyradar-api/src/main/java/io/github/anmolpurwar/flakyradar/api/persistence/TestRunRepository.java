package io.github.anmolpurwar.flakyradar.api.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestRunRepository extends JpaRepository<TestRun, Long> {

    Optional<TestRun> findByRunUuid(UUID runUuid);
}
