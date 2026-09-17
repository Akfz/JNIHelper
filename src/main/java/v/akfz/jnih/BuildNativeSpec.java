package v.akfz.jnih;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import javax.inject.Inject;
import java.util.Collections;

public abstract class BuildNativeSpec {
	private final Property<Boolean> enabled;
	private final DirectoryProperty workingDir;
	private final Property<String> executable;
	private final ListProperty<String> args;

	@Inject
	public BuildNativeSpec(ObjectFactory objects) {
		this.enabled = objects.property(Boolean.class).convention(true);
		this.workingDir = objects.directoryProperty();
		this.executable = objects.property(String.class).convention("make");
		this.args = objects.listProperty(String.class).convention(Collections.emptyList());
	}

	public Property<Boolean> getEnabled() { return enabled; }
	public DirectoryProperty getWorkingDir() { return workingDir; }
	public Property<String> getExecutable() { return executable; }
	public ListProperty<String> getArgs() { return args; }
}