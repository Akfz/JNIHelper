package v.akfz.jnih;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.file.Directory;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.bundling.Jar;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.language.jvm.tasks.ProcessResources;
import v.akfz.jnih.model.Platform;
import v.akfz.jnih.tasks.*;

import java.util.List;

public class JniHelperPlugin implements Plugin<Project> {

	private static final String GROUP = "jni";
	private static final String NATIVE_RUN = "native-run";
	private static final String NATIVE_OUTPUT = "natives";

	@Override
	public void apply(Project project) {
		project.getPluginManager().apply("java-library");

		JniHelperExtension extension = project.getExtensions()
				.create("jni", JniHelperExtension.class, project);

		configureJavaCompilation(project, extension);
		registerBuildNativeTasks(project, extension);
		registerValidationTasks(project, extension);
		registerPackagingTasks(project, extension);
		registerPlatformJars(project);
		configureJavaExecution(project);
		registerCrossCompileTasks(project, extension);
		registerInfoTasks(project);

		project.getLogger().info("JNI Helper Plugin applied successfully.");
	}

	private void configureJavaCompilation(Project project, JniHelperExtension extension) {
		project.getTasks().withType(JavaCompile.class).configureEach(task -> {
			Provider<Directory> headerDir = task.getName().equals("compileTestJava")
					? project.getLayout().getBuildDirectory().dir("generated/jni-headers-test")
					: extension.getHeaderOutputDir();

			task.getOptions().getCompilerArgumentProviders().add(
					() -> List.of("-h", headerDir.get().getAsFile().getAbsolutePath()));

			task.getOutputs().dir(headerDir).withPropertyName("jniHeaders");
		});
	}

	private void registerBuildNativeTasks(Project project, JniHelperExtension extension) {
		project.getTasks().register("buildNative", BuildNativeTask.class, task -> {
			task.setGroup(GROUP);
			task.setDescription("Builds native code using external commands (e.g., CMake, Make)");
			task.dependsOn("compileJava");

			BuildNativeSpec spec = extension.getBuildNative();
			task.getBuildEnabled().set(spec.getEnabled());
			task.getExecutable().set(spec.getExecutable());
			task.getArgs().set(spec.getArgs());
			task.getWorkingDir().set(spec.getWorkingDir());
			task.getWorkingDir().convention(project.getLayout().getProjectDirectory());
		});

		project.getTasks().register("buildNativeDocker", BuildNativeDockerTask.class, task -> {
			task.setGroup(GROUP);
			task.setDescription("Builds native code locally using a Docker container");
			task.dependsOn("compileJava");

			DockerBuildSpec spec = extension.getDockerBuild();
			task.getDockerEnabled().set(spec.getEnabled());
			task.getImageName().set(spec.getImageName());
			task.getSetupCommand().set(spec.getSetupCommand());
			task.getBuildCommand().set(spec.getBuildCommand());
			task.getExtraDockerArgs().set(spec.getExtraDockerArgs());
			task.getSourceDir().convention(project.getLayout().getProjectDirectory().dir("src/main/cpp"));
			task.getOutputDir().set(spec.getOutputDir());
			task.getHeadersDir().set(extension.getHeaderOutputDir());
		});
	}

	private void registerValidationTasks(Project project, JniHelperExtension extension) {
		project.getTasks().register("checkJniImplementation", CheckJniImplementationTask.class, task -> {
			task.setGroup(GROUP);
			task.setDescription("Checks that all generated JNI headers have implementations");
			task.dependsOn("compileJava");
			task.getHeaderDir().set(extension.getHeaderOutputDir());
			task.getSourceFiles().from(extension.getCppSourceFiles());
		});

		project.getTasks().named("build").configure(task -> task.dependsOn("checkJniImplementation"));
	}

	private void registerPackagingTasks(Project project, JniHelperExtension extension) {
		Provider<Directory> nativesDir = project.getLayout().getBuildDirectory().dir(NATIVE_OUTPUT);

		project.getTasks().register("packageNative", PackageNativeTask.class, task -> {
			task.setGroup(GROUP);
			task.setDescription("Packages native libraries");
			task.dependsOn("buildNative", "buildNativeDocker");

			task.getJarLibraries().from(extension.getJar().getLibraries());
			task.getRunLibraries().from(extension.getRun().getLibraries());
			task.getJarWinLibraries().from(extension.getJar().getPlatform().getWin());
			task.getJarLinuxLibraries().from(extension.getJar().getPlatform().getLinux());
			task.getJarMacLibraries().from(extension.getJar().getPlatform().getMac());
			task.getRunWinLibraries().from(extension.getRun().getPlatform().getWin());
			task.getRunLinuxLibraries().from(extension.getRun().getPlatform().getLinux());
			task.getRunMacLibraries().from(extension.getRun().getPlatform().getMac());

			task.getJarPlatformArchs().put("win", extension.getJar().getPlatform().getWinArch());
			task.getJarPlatformArchs().put("linux", extension.getJar().getPlatform().getLinuxArch());
			task.getJarPlatformArchs().put("mac", extension.getJar().getPlatform().getMacArch());

			task.getJarOutputDir().set(nativesDir);
			task.getRunOutputDir().set(project.getLayout().getBuildDirectory().dir(NATIVE_RUN));
		});

		project.getTasks().named("processResources", ProcessResources.class, task -> {
			task.dependsOn("packageNative");
			task.from(nativesDir);
		});
	}

	private void registerPlatformJars(Project project) {
		registerPlatformJar(project, "jarWin", "win", "windows");
		registerPlatformJar(project, "jarLinux", "linux", "linux");
		registerPlatformJar(project, "jarMac", "mac", "macos");
	}

	private void registerPlatformJar(Project project, String taskName, String classifier, String osId) {
		project.getTasks().register(taskName, Jar.class, task -> {
			task.setGroup(GROUP);
			task.setDescription("Creates " + classifier + "-specific JAR");
			task.getArchiveClassifier().set(classifier);
			task.from(project.getLayout().getBuildDirectory().dir(NATIVE_OUTPUT),
					spec -> spec.include("native/" + osId + "-*/**"));
			task.dependsOn("packageNative");
		});
	}

	private void configureJavaExecution(Project project) {
		Provider<String> libPathProvider = project.getLayout()
				.getBuildDirectory()
				.dir(NATIVE_RUN)
				.map(d -> d.dir(Platform.getCurrentFolder()).getAsFile().getAbsolutePath());

		project.getTasks().withType(JavaExec.class).configureEach(task -> {
			task.dependsOn("packageNative");
			task.getJvmArgumentProviders().add(
					() -> List.of("-Djava.library.path=" + libPathProvider.get()));
		});
	}

	private void registerCrossCompileTasks(Project project, JniHelperExtension extension) {
		extension.getCrossCompiles().configureEach(spec -> {
			String taskName = "buildNativeCross" + capitalize(spec.getName());

			project.getTasks().register(taskName, BuildNativeCrossTask.class, task -> {
				task.setGroup(GROUP);
				task.setDescription("Cross-compiles native code for " + spec.getName());
				task.dependsOn("compileJava");

				task.getCrossEnabled().set(spec.getEnabled());
				task.getTarget().set(spec.getTarget());
				task.getExecutable().set(spec.getExecutable());
				task.getArgs().set(spec.getArgs());
				task.getWorkingDir().set(spec.getWorkingDir());
				task.getWorkingDir().convention(project.getLayout().getProjectDirectory());
				task.getOutputDir().set(project.getLayout().getBuildDirectory()
						.dir("native-cross-output/" + spec.getName()));
				task.getJdkPaths().set(extension.getJdks());
			});

			project.getTasks().named("packageNative").configure(t -> t.dependsOn(taskName));
		});
	}

	private void registerInfoTasks(Project project) {
		project.getTasks().register("nativeInfo", NativeInfoTask.class, task -> {
			task.setGroup(GROUP);
			task.setDescription("Shows information about native libraries and platform");
			task.getHeaderOutputPath().set(
					project.getExtensions().getByType(JniHelperExtension.class)
							.getHeaderOutputDir().map(d -> d.getAsFile().getAbsolutePath())
			);
		});
	}

	private String capitalize(String s) {
		if (s == null || s.isEmpty()) return s;
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}
}