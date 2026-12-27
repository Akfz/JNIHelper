package v.akfz.jnih.model;

import org.gradle.api.Action;
import org.gradle.api.Project;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.model.ObjectFactory;
import javax.inject.Inject;

public abstract class NativeLibrarySet {
	private final ConfigurableFileCollection libraries;
	private final PlatformLibraries platform;
	private final Project project;

	@Inject
	public NativeLibrarySet(Project project, ObjectFactory objects) {
		this.project = project;
		this.libraries = objects.fileCollection();
		this.platform = objects.newInstance(PlatformLibraries.class);
	}

	public ConfigurableFileCollection getLibraries() {
		return libraries;
	}

	public PlatformLibraries getPlatform() {
		return platform;
	}

	public void platform(Action<? super PlatformLibraries> action) {
		action.execute(platform);
	}

	public void dependency(String notation) {
		libraries.from(project.getConfigurations()
				.detachedConfiguration(project.getDependencies().create(notation)));
	}
}