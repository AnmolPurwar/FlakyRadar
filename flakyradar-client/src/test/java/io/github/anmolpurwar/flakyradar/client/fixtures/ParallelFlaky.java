package io.github.anmolpurwar.flakyradar.client.fixtures;

import org.testng.annotations.Test;

/** 8 methods that each fail once, run with 4 threads: exercises the recorder under real concurrency. */
public class ParallelFlaky {

    @Test public void m1() { Fixtures.failOnFirstCall("ParallelFlaky.m1"); }
    @Test public void m2() { Fixtures.failOnFirstCall("ParallelFlaky.m2"); }
    @Test public void m3() { Fixtures.failOnFirstCall("ParallelFlaky.m3"); }
    @Test public void m4() { Fixtures.failOnFirstCall("ParallelFlaky.m4"); }
    @Test public void m5() { Fixtures.failOnFirstCall("ParallelFlaky.m5"); }
    @Test public void m6() { Fixtures.failOnFirstCall("ParallelFlaky.m6"); }
    @Test public void m7() { Fixtures.failOnFirstCall("ParallelFlaky.m7"); }
    @Test public void m8() { Fixtures.failOnFirstCall("ParallelFlaky.m8"); }
}
