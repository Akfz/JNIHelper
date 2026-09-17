package v.akfz.jnih;

import org.gradle.api.Action;
import org.gradle.api.NamedDomainObjectContainer;
import org.gradle.api.Project;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.model.ObjectFactory;
import v.akfz.jnih.model.NativeLibrarySet;

import javax.inject.Inject;

public abstract class JniHelperExtension {

	private final NativeLibrarySet jar;
	private final NativeLibrarySet run;
	private final DirectoryProperty headerOutputDir;
	private final BuildNativeSpec buildNative;
	private final DockerBuildSpec dockerBuild;
	private final ConfigurableFileCollection cppSourceFiles;
	private final NamedDomainObjectContainer<CrossCompileSpec> crossCompiles;
	private final JdkPaths jdks;

	@Inject
	public JniHelperExtension(Project project,ObjectFactory objects) {
		this.jar = objects.newInstance(NativeLibrarySet.class);
		this.run = objects.newInstance(NativeLibrarySet.class);
		this.headerOutputDir = objects.directoryProperty()
				.convention(project.getLayout().getBuildDirectory().dir("generated/jni-headers"));

		this.buildNative = objects.newInstance(BuildNativeSpec.class);
		this.buildNative.getWorkingDir().convention(project.getLayout().getProjectDirectory().dir("src/main/cpp"));

		this.dockerBuild = objects.newInstance(DockerBuildSpec.class);
		this.dockerBuild.getOutputDir().convention(
				project.getLayout().getBuildDirectory().dir("native-docker-output")
		);

		this.cppSourceFiles = objects.fileCollection();
		this.cppSourceFiles.from(project.fileTree("src/main/cpp")
				.include("**/*.c", "**/*.cc", "**/*.cpp", "**/*.cxx"));

		this.crossCompiles = objects.domainObjectContainer(CrossCompileSpec.class,
				name -> objects.newInstance(CrossCompileSpec.class, name));

		this.jdks = objects.newInstance(JdkPaths.class, project);
	}

	public NativeLibrarySet getJar() { return jar; }
	public NativeLibrarySet getRun() { return run; }
	public DirectoryProperty getHeaderOutputDir() { return headerOutputDir; }
	public BuildNativeSpec getBuildNative() { return buildNative; }
	public DockerBuildSpec getDockerBuild() { return dockerBuild; }
	public ConfigurableFileCollection getCppSourceFiles() { return cppSourceFiles; }
	public NamedDomainObjectContainer<CrossCompileSpec> getCrossCompiles() { return crossCompiles; }
	public void crossCompile(Action<? super NamedDomainObjectContainer<CrossCompileSpec>> action) { action.execute(crossCompiles); }
	public JdkPaths getJdks() { return jdks; }
	public void jdks(Action<? super JdkPaths> action) { action.execute(jdks); }

	public void packageNative(Action<PackageNativeSpec> action) {
		PackageNativeSpec spec = new PackageNativeSpec(jar, run);
		action.execute(spec);
	}

	public void buildNative(Action<? super BuildNativeSpec> action) {
		action.execute(buildNative);
	}

	public void dockerBuild(Action<? super DockerBuildSpec> action) {
		action.execute(dockerBuild);
	}
}