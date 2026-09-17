package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.tasks.*;
import v.akfz.jnih.model.Platform;

import javax.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public abstract class PackageNativeTask extends DefaultTask {

	@Inject
	protected abstract FileSystemOperations getFileSystemOperations();

	@InputFiles @Optional public abstract ConfigurableFileCollection getJarLibraries();
	@InputFiles @Optional public abstract ConfigurableFileCollection getRunLibraries();
	@InputFiles @Optional public abstract ConfigurableFileCollection getJarWinLibraries();
	@InputFiles @Optional public abstract ConfigurableFileCollection getJarLinuxLibraries();
	@InputFiles @Optional public abstract ConfigurableFileCollection getJarMacLibraries();
	@InputFiles @Optional public abstract ConfigurableFileCollection getRunWinLibraries();
	@InputFiles @Optional public abstract ConfigurableFileCollection getRunLinuxLibraries();
	@InputFiles @Optional public abstract ConfigurableFileCollection getRunMacLibraries();

	@OutputDirectory public abstract DirectoryProperty getJarOutputDir();
	@OutputDirectory public abstract DirectoryProperty getRunOutputDir();

	@TaskAction
	public void packageNative() throws IOException {
		File jarOut = getJarOutputDir().getAsFile().get();
		File runOut = getRunOutputDir().getAsFile().get();

		boolean hasJar = !getJarLibraries().isEmpty();
		boolean hasRun = !getRunLibraries().isEmpty();
		boolean hasJarPlatform = !getJarWinLibraries().isEmpty()
				|| !getJarLinuxLibraries().isEmpty()
				|| !getJarMacLibraries().isEmpty();
		boolean hasRunPlatform = !getRunWinLibraries().isEmpty()
				|| !getRunLinuxLibraries().isEmpty()
				|| !getRunMacLibraries().isEmpty();

		if (!hasJar && !hasRun && !hasJarPlatform && !hasRunPlatform) {
			getLogger().lifecycle("packageNative skipped (no libraries configured)");
			return;
		}

		if (hasJar) packageForJar(jarOut);
		if (hasRun) packageForRun(runOut);
		if (hasJarPlatform) packagePlatformForJar(jarOut);
		if (hasRunPlatform) packagePlatformForRun(runOut);

		deleteEmptySubdirs(jarOut);
		deleteEmptySubdirs(runOut);
	}

	private void packageForJar(File outputDir) throws IOException {
		getLogger().lifecycle("Packaging libraries for JAR...");
		for (File lib : getJarLibraries()) {
			if (!lib.exists()) {
				getLogger().warn("Library not found: " + lib);
				continue;
			}
			Platform.Os os = Platform.detectFromExtension(getExtension(lib.getName()));
			Platform.Arch arch = Platform.getDefaultArch();
			copyLibrary(lib, new File(outputDir, Platform.getFolderName(os, arch)), os);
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
			if (libOs != currentOs) {
				getLogger().lifecycle("  Skipped (not current OS): " + lib.getName());
				continue;
			}
			copyLibrary(lib, new File(outputDir, currentFolder), libOs);
		}
	}

	private void packagePlatformForJar(File outputDir) throws IOException {
		getLogger().lifecycle("Packaging platform-specific libraries for JAR...");
		packagePlatformLibraries(getJarWinLibraries(), outputDir, Platform.Os.WINDOWS);
		packagePlatformLibraries(getJarLinuxLibraries(), outputDir, Platform.Os.LINUX);
		packagePlatformLibraries(getJarMacLibraries(), outputDir, Platform.Os.MACOS);
	}

	private void packagePlatformForRun(File outputDir) throws IOException {
		getLogger().lifecycle("Packaging platform-specific libraries for run...");
		packagePlatformLibraries(getRunWinLibraries(), outputDir, Platform.Os.WINDOWS);
		packagePlatformLibraries(getRunLinuxLibraries(), outputDir, Platform.Os.LINUX);
		packagePlatformLibraries(getRunMacLibraries(), outputDir, Platform.Os.MACOS);
	}

	private void packagePlatformLibraries(ConfigurableFileCollection libraries,
	                                      File outputDir, Platform.Os os) throws IOException {
		if (libraries.isEmpty()) return;
		String folder = Platform.getFolderName(os, Platform.Arch.X86_64);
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

	private void deleteEmptySubdirs(File dir) {
		File[] children = dir.listFiles();
		if (children == null) return;
		for (File child : children) {
			if (child.isDirectory()) {
				File[] sub = child.listFiles();
				if (sub == null || sub.length == 0) {
					getFileSystemOperations().delete(spec -> spec.delete(child));
				}
			}
		}
		File[] remaining = dir.listFiles();
		if (remaining == null || remaining.length == 0) {
			getFileSystemOperations().delete(spec -> spec.delete(dir));
		}
	}

	private String getExtension(String filename) {
		int dot = filename.lastIndexOf('.');
		return dot > 0 ? filename.substring(dot) : "";
	}
}