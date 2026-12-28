package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.*;
import org.gradle.process.ExecOperations;
import org.gradle.work.DisableCachingByDefault;

import javax.inject.Inject;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@DisableCachingByDefault(because = "Runs a native build inside a Docker container; not cacheable")
public abstract class BuildNativeDockerTask extends DefaultTask {

	@Inject
	protected abstract ExecOperations getExecOperations();

	@Input @Optional public abstract Property<Boolean> getDockerEnabled();
	@Input @Optional public abstract Property<String> getImageName();
	@Input @Optional public abstract Property<String> getSetupCommand();
	@Input @Optional public abstract Property<String> getBuildCommand();
	@Internal public abstract DirectoryProperty getSourceDir();
	@Internal public abstract DirectoryProperty getHeadersDir();
	@Internal public abstract DirectoryProperty getOutputDir();
	@Input @Optional public abstract ListProperty<String> getExtraDockerArgs();

	@TaskAction
	public void build() {
		if (!getDockerEnabled().getOrElse(false)) {
			getLogger().info("buildNativeDocker skipped (disabled in configuration)");
			return;
		}

		String build = getBuildCommand().getOrElse("");
		if (build.isBlank()) {
			getLogger().warn("buildNativeDocker: buildCommand is empty, nothing to do.");
			return;
		}

		File sourceDir = getSourceDir().getAsFile().get();
		File outputDir = getOutputDir().getAsFile().get();
		File headersDir = getHeadersDir().getAsFile().get();

		outputDir.mkdirs();

		String image = getImageName().getOrElse("ubuntu:22.04");
		String setup = getSetupCommand().getOrElse("");
		String fullCommand = (setup.isEmpty() ? "" : setup + " && ") + build;

		String command = fullCommand
				+ "; rc=$?; chown -R \"$(stat -c %u:%g /workspace)\" /output /workspace 2>/dev/null || true; exit $rc";

		getLogger().lifecycle("Starting Docker native build (" + image + "), source: " + sourceDir.getAbsolutePath());

		List<String> dockerArgs = new ArrayList<>();
		dockerArgs.add("run");
		dockerArgs.add("--rm");

		dockerArgs.add("-v");
		dockerArgs.add(sourceDir.getAbsolutePath() + ":/workspace");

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
		dockerArgs.add(command);

		getExecOperations().exec(spec -> {
			spec.setExecutable("docker");
			spec.args(dockerArgs);
			spec.setStandardOutput(System.out);
			spec.setErrorOutput(System.err);
		});

		getLogger().lifecycle("Docker build completed. Artifacts: " + outputDir.getAbsolutePath());
	}
}