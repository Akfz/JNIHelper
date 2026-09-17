package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.Directory;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.process.ExecOperations;
import org.gradle.process.ExecResult;

import javax.inject.Inject;
import java.io.File;
import java.util.Collections;

public abstract class BuildNativeTask extends DefaultTask {

	@Inject
	protected abstract ExecOperations getExecOperations();

	@Input
	@Optional
	public abstract Property<Boolean> getBuildEnabled();

	@Internal
	public abstract DirectoryProperty getWorkingDir();

	@Input
	@Optional
	public abstract Property<String> getExecutable();

	@Input
	@Optional
	public abstract ListProperty<String> getArgs();

	@TaskAction
	public void build() {
		if (!getBuildEnabled().getOrElse(true)) {
			getLogger().lifecycle("buildNative skipped (disabled in configuration)");
			return;
		}

		String exec = getExecutable().getOrElse("make");

		File workDir = getWorkingDir().map(Directory::getAsFile)
				.getOrElse(getProject().getLayout().getProjectDirectory().getAsFile());

		getLogger().lifecycle("==================================================");
		getLogger().lifecycle("Starting native build...");
		getLogger().lifecycle("Working directory: " + workDir.getAbsolutePath());
		getLogger().lifecycle("Command: " + exec + " " + String.join(" ", getArgs().getOrElse(Collections.emptyList())));
		getLogger().lifecycle("==================================================");

		ExecResult result = getExecOperations().exec(spec -> {
			spec.setExecutable(exec);
			spec.setWorkingDir(workDir);
			spec.args(getArgs().getOrElse(Collections.emptyList()));
			spec.setStandardOutput(System.out);
			spec.setErrorOutput(System.err);
		});

		if (result.getExitValue() != 0) {
			throw new RuntimeException("Native build failed with exit code: " + result.getExitValue() +
					". Check the logs above for compiler errors.");
		}

		getLogger().lifecycle("==================================================");
		getLogger().lifecycle("Native build completed successfully.");
		getLogger().lifecycle("==================================================");
	}
}