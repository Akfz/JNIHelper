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
import v.akfz.jnih.JdkPaths;

import javax.inject.Inject;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@DisableCachingByDefault(because = "Runs an external cross-compilation command; outputs are managed externally")
public abstract class BuildNativeCrossTask extends DefaultTask {

	@Inject
	protected abstract ExecOperations getExecOperations();

	@Input @Optional public abstract Property<Boolean> getCrossEnabled();
	@Input @Optional public abstract Property<String> getTarget();
	@Internal public abstract DirectoryProperty getWorkingDir();
	@Input @Optional public abstract Property<String> getExecutable();
	@Input @Optional public abstract ListProperty<String> getArgs();
	@Internal public abstract Property<JdkPaths> getJdkPaths();
	@Internal public abstract DirectoryProperty getOutputDir();

	@TaskAction
	public void build() {
		if (!getCrossEnabled().getOrElse(false)) {
			getLogger().info("buildNativeCross (" + getTarget().getOrElse("unknown") + ") skipped");
			return;
		}

		File workDir = getWorkingDir().getAsFile().get();
		File outputDir = getOutputDir().getAsFile().get();
		outputDir.mkdirs();

		String exec = getExecutable().getOrElse("g++");
		List<String> args = getArgs().getOrElse(Collections.emptyList());

		Map<String, String> extraEnv = new HashMap<>();
		extraEnv.put("JNI_OUTPUT_DIR", outputDir.getAbsolutePath());
		if (getJdkPaths().isPresent()) {
			File[] jniDirs = getJdkPaths().get().getJniIncludeDirs(getTarget().getOrElse("unknown"));
			if (jniDirs.length > 0) {
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < jniDirs.length; i++) {
					if (i > 0) sb.append(';');
					sb.append(jniDirs[i].getAbsolutePath());
				}
				extraEnv.put("CROSS_JNI_INCLUDE_DIRS", sb.toString());
				getLogger().info("Using JDK JNI headers for " + getTarget().getOrElse("unknown"));
			} else {
				getLogger().warn("No JDK configured for target '" + getTarget().getOrElse("unknown") + "'.");
			}
		}

		getLogger().lifecycle("Starting cross-compilation for " + getTarget().getOrElse("unknown")
				+ " in " + workDir.getAbsolutePath() + ": " + exec + " " + String.join(" ", args));

		getExecOperations().exec(spec -> {
			spec.setExecutable(exec);
			spec.setWorkingDir(workDir);
			spec.args(args);
			spec.environment(extraEnv);
			spec.setStandardOutput(System.out);
			spec.setErrorOutput(System.err);
		});

		getLogger().lifecycle("Cross-compilation completed. Declared output dir: " + outputDir.getAbsolutePath());
	}
}