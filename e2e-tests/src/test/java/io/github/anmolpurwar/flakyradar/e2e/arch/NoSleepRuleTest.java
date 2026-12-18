package io.github.anmolpurwar.flakyradar.e2e.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.testng.annotations.Test;

/**
 * Architecture rule enforced on every build: no fixed sleeps anywhere in the framework or the tests.
 *
 * <p>Sleeps make a suite slow (always waits the full time) and flaky (sometimes the time isn't enough).
 * Explicit waits for a condition are the only allowed way to wait. ArchUnit checks the compiled bytecode,
 * so it also catches sleeps hidden in helper methods.
 */
public class NoSleepRuleTest {

    @Test(description = "No code calls Thread.sleep or TimeUnit.sleep; use explicit waits instead")
    public void noFixedSleeps() {
        JavaClasses classes = new ClassFileImporter().importPackages("io.github.anmolpurwar.flakyradar.e2e");

        ArchRule rule = noClasses()
                .should().callMethod(Thread.class, "sleep", long.class)
                .orShould().callMethod(Thread.class, "sleep", long.class, int.class)
                .orShould().callMethod(Thread.class, "sleep", Duration.class)
                .orShould().callMethod(TimeUnit.class, "sleep", long.class)
                .because("fixed sleeps make tests slow and flaky; wait for a condition with WebDriverWait instead");

        rule.check(classes);
    }
}
