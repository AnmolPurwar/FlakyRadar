package io.github.anmolpurwar.flakyradar.api.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TestExecutionRepository extends JpaRepository<TestExecution, Long> {

    long countByRun_Id(Long runId);
}
