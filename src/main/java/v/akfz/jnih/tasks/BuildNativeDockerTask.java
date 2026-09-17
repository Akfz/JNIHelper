package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.Directory;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.*;
import org.gradle.process.ExecOperations;
import org.gradle.process.ExecResult;

import javax.inject.Inject;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class BuildNativeDockerTask extends DefaultTask {

	@Inject
	protected abstract ExecOperations getExecOperations();

	@Input
	@Optional
	public abstract Property<Boolean> getDockerEnabled();

	@Input
	@Optional
	public abstract Property<String> getImageName();

	@Input
	@Optional
	public abstract Property<String> getSetupCommand();

	@Input
	@Optional
	public abstract Property<String> getBuildCommand();

	@InputDirectory
	@Optional
	public abstract DirectoryProperty getSourceDir();

	@Internal
	public abstract DirectoryProperty getOutputDir();

	@Input
	@Optional
	public abstract ListProperty<String> getExtraDockerArgs();

	@TaskAction
	public void build() {
		if (!getDockerEnabled().getOrElse(false)) {
			getLogger().lifecycle("buildNativeDocker skipped (disabled in configuration)");
			return;
		}

		File sourceDir = getSourceDir().map(Directory::getAsFile)
				.getOrElse(getProject().getLayout().getProjectDirectory().dir("src/main/cpp").getAsFile());
		File outputDir = getOutputDir().map(Directory::getAsFile)
				.getOrElse(getProject().getLayout().getBuildDirectory().dir("native-docker-output").get().getAsFile());
		File headersDir = getProject().getLayout().getBuildDirectory().dir("generated/jni-headers").get().getAsFile();

		outputDir.mkdirs();

		String image = getImageName().getOrElse("ubuntu:22.04");
		String setup = getSetupCommand().getOrElse("");
		String build = getBuildCommand().getOrElse("");
		String fullCommand = (setup.isEmpty() ? "" : setup + " && ") + build;

		getLogger().lifecycle("==================================================");
		getLogger().lifecycle("Starting LOCAL Docker cross-compilation...");
		getLogger().lifecycle("Image: " + image);
		getLogger().lifecycle("Source mounted from: " + sourceDir.getAbsolutePath());
		getLogger().lifecycle("Headers mounted from: " + headersDir.getAbsolutePath());
		getLogger().lifecycle("Output mounted to: " + outputDir.getAbsolutePath());
		getLogger().lifecycle("==================================================");

		List<String> dockerArgs = new ArrayList<>();
		dockerArgs.add("run");
		dockerArgs.add("--rm");

		dockerArgs.add("-v");
		dockerArgs.add(sourceDir.getAbsolutePath() + ":/workspace:ro");

		if (headersDir.exists()) {
			dockerArgs.add("-v");
			dockerArgs.add(headersDir.getAbsolutePath() + ":/headers:ro");
		}

		dockerArgs.add("-v");
		dockerArgs.add(outputDir.getAbsolutePath() + ":/output");

		dockerArgs.add("-w");
		dockerArgs.add("/workspace");
		dockerArgs.addAll(getExtraDockerArgs().getOrElse(Collections.emptyList()));
		dockerArgs.add(image);
		dockerArgs.add("sh");
		dockerArgs.add("-c");
		dockerArgs.add(fullCommand);

		ExecResult result = getExecOperations().exec(spec -> {
			spec.setExecutable("docker");
			spec.args(dockerArgs);
			spec.setStandardOutput(System.out);
			spec.setErrorOutput(System.err);
		});

		if (result.getExitValue() != 0) {
			throw new RuntimeException("Docker build failed with exit code: " + result.getExitValue());
		}

		getLogger().lifecycle("==================================================");
		getLogger().lifecycle("Docker cross-compilation completed successfully!");
		getLogger().lifecycle("Artifacts are available in: " + outputDir.getAbsolutePath());
		getLogger().lifecycle("==================================================");
	}
}