package v.akfz.jnih;

import groovy.lang.Closure;
import org.gradle.api.Action;
import v.akfz.jnih.model.NativeLibrarySet;

public class PackageNativeSpec {
	private final NativeLibrarySet jar;
	private final NativeLibrarySet run;

	public PackageNativeSpec(NativeLibrarySet jar, NativeLibrarySet run) {
		this.jar = jar;
		this.run = run;
	}

	public NativeLibrarySet getJar() { return jar; }
	public NativeLibrarySet getRun() { return run; }

	public void jar(Action<? super NativeLibrarySet> action) { action.execute(jar); }
	public void run(Action<? super NativeLibrarySet> action) { action.execute(run); }

	public void jar(Closure<?> closure) { configure(closure, jar); }
	public void run(Closure<?> closure) { configure(closure, run); }

	private static void configure(Closure<?> closure, Object target) {
		Closure<?> copy = (Closure<?>) closure.clone();
		copy.setDelegate(target);
		copy.setResolveStrategy(Closure.DELEGATE_FIRST);
		copy.call();
	}
}