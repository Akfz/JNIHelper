package v.akfz.jnih;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import javax.inject.Inject;
import java.util.Collections;

public abstract class DockerBuildSpec {
	private final Property<Boolean> enabled;
	private final Property<String> imageName;
	private final Property<String> setupCommand;
	private final Property<String> buildCommand;
	private final DirectoryProperty outputDir;
	private final ListProperty<String> extraDockerArgs;

	@Inject
	public DockerBuildSpec(ObjectFactory objects) {
		this.enabled = objects.property(Boolean.class).convention(false);
		this.imageName = objects.property(String.class).convention("ubuntu:22.04");
		this.setupCommand = objects.property(String.class).convention("apt-get update && apt-get install -y build-essential cmake");
		this.buildCommand = objects.property(String.class).convention("cmake -S . -B build && cmake --build build");
		this.outputDir = objects.directoryProperty();
		this.extraDockerArgs = objects.listProperty(String.class).convention(Collections.emptyList());
	}

	public Property<Boolean> getEnabled() { return enabled; }
	public Property<String> getImageName() { return imageName; }
	public Property<String> getSetupCommand() { return setupCommand; }
	public Property<String> getBuildCommand() { return buildCommand; }
	public DirectoryProperty getOutputDir() { return outputDir; }
	public ListProperty<String> getExtraDockerArgs() { return extraDockerArgs; }
}