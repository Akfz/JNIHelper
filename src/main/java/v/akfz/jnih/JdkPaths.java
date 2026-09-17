package v.akfz.jnih;

import org.gradle.api.Project;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.model.ObjectFactory;

import javax.inject.Inject;
import java.io.File;

public abstract class JdkPaths {

	private final DirectoryProperty windows;
	private final DirectoryProperty linux;
	private final DirectoryProperty macos;

	@Inject
	public JdkPaths(Project project, ObjectFactory objects) {
		this.windows = objects.directoryProperty()
				.convention(project.getLayout().getProjectDirectory().dir("java/winjava"));
		this.linux = objects.directoryProperty()
				.convention(project.getLayout().getProjectDirectory().dir("java/linuxjava"));
		this.macos = objects.directoryProperty()
				.convention(project.getLayout().getProjectDirectory().dir("java/macjava"));
	}

	public DirectoryProperty getWindows() { return windows; }
	public DirectoryProperty getLinux() { return linux; }
	public DirectoryProperty getMacos() { return macos; }

	public File[] getJniIncludeDirs(String platform) {
		DirectoryProperty jdkProp = switch (platform.toLowerCase()) {
			case "windows", "win" -> windows;
			case "linux" -> linux;
			case "macos", "mac" -> macos;
			default -> null;
		};

		if (jdkProp == null || !jdkProp.isPresent()) {
			return new File[0];
		}

		File jdkDir = jdkProp.get().getAsFile();
		if (!jdkDir.exists()) {
			return new File[0];
		}

		File includeDir = new File(jdkDir, "include");
		if (!includeDir.exists()) {
			return new File[0];
		}

		String platformSubdir = switch (platform.toLowerCase()) {
			case "windows", "win" -> "win32";
			case "linux" -> "linux";
			case "macos", "mac" -> "darwin";
			default -> null;
		};

		File platformDir = platformSubdir != null ? new File(includeDir, platformSubdir) : null;

		if (platformDir != null && platformDir.exists()) {
			return new File[] { includeDir, platformDir };
		} else {
			return new File[] { includeDir };
		}
	}
}