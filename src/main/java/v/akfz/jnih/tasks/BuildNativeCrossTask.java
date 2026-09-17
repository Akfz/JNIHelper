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
import v.akfz.jnih.JdkPaths;

import javax.inject.Inject;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class BuildNativeCrossTask extends DefaultTask {

	@Inject
	protected abstract ExecOperations getExecOperations();

	@Input
	@Optional
	public abstract Property<Boolean> getCrossEnabled();

	@Input
	@Optional
	public abstract Property<String> getTarget();

	@Internal
	public abstract DirectoryProperty getWorkingDir();

	@Input
	@Optional
	public abstract Property<String> getExecutable();

	@Input
	@Optional
	public abstract ListProperty<String> getArgs();

	@Internal
	public abstract Property<JdkPaths> getJdkPaths();

	@Internal
	public abstract DirectoryProperty getOutputDir();

	@TaskAction
	public void build() {
		if (!getCrossEnabled().getOrElse(false)) {
			getLogger().lifecycle("buildNativeCross (" + getTarget().getOrElse("unknown") + ") skipped");
			return;
		}

		File workDir = getWorkingDir().map(Directory::getAsFile)
				.getOrElse(getProject().getLayout().getProjectDirectory().getAsFile());
		File outputDir = getOutputDir().map(Directory::getAsFile)
				.getOrElse(getProject().getLayout().getBuildDirectory().dir("native-cross-output").get().getAsFile());
		outputDir.mkdirs();

		String exec = getExecutable().getOrElse("g++");
		List<String> args = getArgs().getOrElse(Collections.emptyList());

		Map<String, String> extraEnv = new HashMap<>();
		if (getJdkPaths().isPresent()) {
			File[] jniDirs = getJdkPaths().get().getJniIncludeDirs(getTarget().getOrElse("unknown"));
			if (jniDirs.length > 0) {
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < jniDirs.length; i++) {
					if (i > 0) sb.append(';');
					sb.append(jniDirs[i].getAbsolutePath());
				}
				extraEnv.put("CROSS_JNI_INCLUDE_DIRS", sb.toString());
				getLogger().lifecycle("Using JDK JNI headers for " + getTarget().getOrElse("unknown") + ":");
				for (File dir : jniDirs) {
					getLogger().lifecycle("  - " + dir.getAbsolutePath());
				}
			} else {
				getLogger().warn("No JDK configured for target '" + getTarget().getOrElse("unknown") + "'.");
			}
		}

		getLogger().lifecycle("==================================================");
		getLogger().lifecycle("Starting cross-compilation for: " + getTarget().getOrElse("unknown"));
		getLogger().lifecycle("Working directory: " + workDir.getAbsolutePath());
		getLogger().lifecycle("Command: " + exec + " " + String.join(" ", args));
		getLogger().lifecycle("==================================================");

		ExecResult result = getExecOperations().exec(spec -> {
			spec.setExecutable(exec);
			spec.setWorkingDir(workDir);
			spec.args(args);
			spec.environment(extraEnv);
			spec.setStandardOutput(System.out);
			spec.setErrorOutput(System.err);
		});

		if (result.getExitValue() != 0) {
			throw new RuntimeException("Cross-compilation failed with exit code: " + result.getExitValue());
		}

		getLogger().lifecycle("==================================================");
		getLogger().lifecycle("Cross-compilation completed! Output: " + outputDir.getAbsolutePath());
		getLogger().lifecycle("==================================================");
	}
}