package runners;

/**
 * Shared thread-local for browser name, used by all runners.
 * Each runner's @BeforeClass sets this, and Cucumber scenario threads
 * inherit the value via InheritableThreadLocal.
 */
public class RunnerContext {
    public static final InheritableThreadLocal<String> BROWSER = new InheritableThreadLocal<>();
}

