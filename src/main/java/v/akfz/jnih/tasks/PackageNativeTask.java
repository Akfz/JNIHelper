package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.*;
import v.akfz.jnih.model.Platform;

import javax.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

@CacheableTask
public abstract class PackageNativeTask extends DefaultTask {

	@Inject
	protected abstract FileSystemOperations getFileSystemOperations();

	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getJarLibraries();
	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getRunLibraries();
	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getJarWinLibraries();
	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getJarLinuxLibraries();
	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getJarMacLibraries();
	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getRunWinLibraries();
	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getRunLinuxLibraries();
	@InputFiles @Optional @PathSensitive(PathSensitivity.RELATIVE) public abstract ConfigurableFileCollection getRunMacLibraries();

	@Input @Optional public abstract MapProperty<String, String> getJarPlatformArchs();

	@OutputDirectory public abstract DirectoryProperty getJarOutputDir();
	@OutputDirectory public abstract DirectoryProperty getRunOutputDir();

	@TaskAction
	public void packageNative() throws IOException {
		File jarOut = getJarOutputDir().getAsFile().get();
		File runOut = getRunOutputDir().getAsFile().get();

		getFileSystemOperations().delete(spec -> spec.delete(jarOut, runOut));

		boolean hasJar = !getJarLibraries().isEmpty();
		boolean hasRun = !getRunLibraries().isEmpty();
		boolean hasJarPlatform = !getJarWinLibraries().isEmpty()
				|| !getJarLinuxLibraries().isEmpty()
				|| !getJarMacLibraries().isEmpty();
		boolean hasRunPlatform = !getRunWinLibraries().isEmpty()
				|| !getRunLinuxLibraries().isEmpty()
				|| !getRunMacLibraries().isEmpty();

		if (!hasJar && !hasRun && !hasJarPlatform && !hasRunPlatform) {
			getLogger().info("packageNative: no libraries configured");
			return;
		}

		if (hasJar) packageForJar(jarOut);
		if (hasRun) packageForRun(runOut);
		if (hasJarPlatform) packagePlatformForJar(jarOut);
		if (hasRunPlatform) packagePlatformForRun(runOut);
	}

	private void packageForJar(File outputDir) throws IOException {
		getLogger().lifecycle("Packaging libraries for JAR...");
		Platform.Arch arch = Platform.getCurrentArch();
		for (File lib : getJarLibraries()) {
			if (!lib.exists()) {
				getLogger().warn("Library not found: " + lib);
				continue;
			}
			Platform.Os os = Platform.detectFromExtension(getExtension(lib.getName()));
			if (os == null) {
				getLogger().warn("Unknown library extension, skipped: " + lib.getName());
				continue;
			}
			copyLibrary(lib, new File(outputDir, "native/" + Platform.getFolderName(os, arch)), os);
		}
	}

	private void packageForRun(File outputDir) throws IOException {
		String currentFolder = Platform.getCurrentFolder();
		Platform.Os currentOs = Platform.getCurrentOs();
		getLogger().lifecycle("Packaging libraries for run (" + currentFolder + ")...");
		for (File lib : getRunLibraries()) {
			if (!lib.exists()) {
				getLogger().warn("Library not found: " + lib);
				continue;
			}
			Platform.Os libOs = Platform.detectFromExtension(getExtension(lib.getName()));
			if (libOs == null) {
				getLogger().warn("Unknown library extension, skipped: " + lib.getName());
				continue;
			}
			if (libOs != currentOs) {
				getLogger().info("  Skipped (not current OS): " + lib.getName());
				continue;
			}
			copyLibrary(lib, new File(outputDir, currentFolder), libOs);
		}
	}

	private void packagePlatformForJar(File outputDir) throws IOException {
		getLogger().lifecycle("Packaging platform-specific libraries for JAR...");
		packagePlatformLibraries(getJarWinLibraries(), outputDir, Platform.Os.WINDOWS,
				Platform.archFromId(getJarPlatformArchs().getting("win").getOrElse("x86_64")));
		packagePlatformLibraries(getJarLinuxLibraries(), outputDir, Platform.Os.LINUX,
				Platform.archFromId(getJarPlatformArchs().getting("linux").getOrElse("x86_64")));
		packagePlatformLibraries(getJarMacLibraries(), outputDir, Platform.Os.MACOS,
				Platform.archFromId(getJarPlatformArchs().getting("mac").getOrElse("x86_64")));
	}

	private void packagePlatformForRun(File outputDir) throws IOException {
		Platform.Os currentOs = Platform.getCurrentOs();
		File target = new File(outputDir, Platform.getCurrentFolder());
		ConfigurableFileCollection libs;
		if (currentOs == Platform.Os.WINDOWS) libs = getRunWinLibraries();
		else if (currentOs == Platform.Os.LINUX) libs = getRunLinuxLibraries();
		else if (currentOs == Platform.Os.MACOS) libs = getRunMacLibraries();
		else return;

		for (File lib : libs) {
			if (!lib.exists()) {
				getLogger().warn("Library not found: " + lib);
				continue;
			}
			copyLibrary(lib, target, currentOs);
		}
	}

	private void packagePlatformLibraries(ConfigurableFileCollection libraries,
	                                      File outputDir, Platform.Os os, Platform.Arch arch) throws IOException {
		if (libraries.isEmpty()) return;
		String folder = "native/" + Platform.getFolderName(os, arch);
		for (File lib : libraries) {
			if (!lib.exists()) {
				getLogger().warn("Library not found: " + lib);
				continue;
			}
			copyLibrary(lib, new File(outputDir, folder), os);
		}
	}

	private void copyLibrary(File lib, File targetDir, Platform.Os os) throws IOException {
		targetDir.mkdirs();
		File targetFile = new File(targetDir, lib.getName());
		Files.copy(lib.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
		getLogger().lifecycle("  " + targetDir.getName() + "/" + lib.getName());
	}

	private String getExtension(String filename) {
		String lower = filename.toLowerCase();
		if (lower.matches(".*\\.so(\\.\\d+)*$")) {
			return ".so";
		}
		int dot = filename.lastIndexOf('.');
		return dot > 0 ? filename.substring(dot) : "";
	}
}