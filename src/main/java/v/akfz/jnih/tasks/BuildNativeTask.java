package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.process.ExecOperations;
import org.gradle.work.DisableCachingByDefault;

import javax.inject.Inject;
import java.io.File;
import java.util.Collections;

@DisableCachingByDefault(because = "Runs an external native build command; outputs are managed by the external build system")
public abstract class BuildNativeTask extends DefaultTask {

	@Inject
	protected abstract ExecOperations getExecOperations();

	@Input @Optional public abstract Property<Boolean> getBuildEnabled();
	@Internal public abstract DirectoryProperty getWorkingDir();
	@Input @Optional public abstract Property<String> getExecutable();
	@Input @Optional public abstract ListProperty<String> getArgs();

	@TaskAction
	public void build() {
		if (!getBuildEnabled().getOrElse(true)) {
			getLogger().info("buildNative skipped (disabled in configuration)");
			return;
		}

		String exec = getExecutable().getOrElse("make");
		File workDir = getWorkingDir().getAsFile().get();

		getLogger().lifecycle("Starting native build in " + workDir.getAbsolutePath()
				+ ": " + exec + " " + String.join(" ", getArgs().getOrElse(Collections.emptyList())));

		getExecOperations().exec(spec -> {
			spec.setExecutable(exec);
			spec.setWorkingDir(workDir);
			spec.args(getArgs().getOrElse(Collections.emptyList()));
			spec.setStandardOutput(System.out);
			spec.setErrorOutput(System.err);
		});

		getLogger().lifecycle("Native build completed successfully.");
	}
}