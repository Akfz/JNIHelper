package v.akfz.jnih;

import org.gradle.api.Named;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

import javax.inject.Inject;
import java.util.Collections;

public abstract class CrossCompileSpec implements Named {

	private final String name;
	private final Property<Boolean> enabled;
	private final Property<String> target;
	private final DirectoryProperty workingDir;
	private final Property<String> executable;
	private final ListProperty<String> args;

	@Inject
	public CrossCompileSpec(String name, ObjectFactory objects) {
		this.name = name;
		this.enabled = objects.property(Boolean.class).convention(false);
		this.target = objects.property(String.class).convention("windows");
		this.workingDir = objects.directoryProperty();
		this.executable = objects.property(String.class).convention("x86_64-w64-mingw32-g++");
		this.args = objects.listProperty(String.class).convention(Collections.emptyList());
	}

	@Override
	public String getName() {
		return name;
	}

	public Property<Boolean> getEnabled() { return enabled; }
	public Property<String> getTarget() { return target; }
	public DirectoryProperty getWorkingDir() { return workingDir; }
	public Property<String> getExecutable() { return executable; }
	public ListProperty<String> getArgs() { return args; }
}