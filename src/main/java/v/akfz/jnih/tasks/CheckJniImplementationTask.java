package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public abstract class CheckJniImplementationTask extends DefaultTask {

	@InputDirectory
	public abstract DirectoryProperty getHeaderDir();

	@InputFiles
	public abstract ConfigurableFileCollection getSourceFiles();

	@TaskAction
	public void check() throws Exception {
		File headerDir = getHeaderDir().getAsFile().get();
		if (!headerDir.exists()) {
			getLogger().lifecycle("checkJniImplementation skipped: no headers generated yet.");
			return;
		}

		List<String> declaredMethods = new ArrayList<>();
		Pattern headerPattern = Pattern.compile("JNIEXPORT\\s+\\w+\\s+JNICALL\\s+(Java_\\w+)\\s*\\(");

		Files.walk(headerDir.toPath())
				.filter(p -> p.toString().endsWith(".h"))
				.forEach(path -> {
					try {
						String content = Files.readString(path);
						Matcher matcher = headerPattern.matcher(content);
						while (matcher.find()) {
							declaredMethods.add(matcher.group(1));
						}
					} catch (Exception e) {
						throw new RuntimeException("Failed to read header: " + path, e);
					}
				});

		if (declaredMethods.isEmpty()) {
			getLogger().lifecycle("checkJniImplementation: no JNI methods found in headers.");
			return;
		}

		String allCppContent = getSourceFiles().getFiles().stream()
				.filter(this::isCppSource)
				.map(f -> {
					try {
						return Files.readString(f.toPath());
					} catch (Exception e) {
						return "";
					}
				})
				.collect(Collectors.joining("\n"));

		List<String> missingImplementations = new ArrayList<>();
		for (String methodName : declaredMethods) {
			Pattern implPattern = Pattern.compile("JNIEXPORT\\s+\\w+\\s+JNICALL\\s+" + Pattern.quote(methodName) + "\\s*\\(");
			if (!implPattern.matcher(allCppContent).find()) {
				missingImplementations.add(methodName);
			}
		}

		if (!missingImplementations.isEmpty()) {
			String errorMsg = "JNI Implementation Check Failed!\n" +
					"The following native methods are declared in Java but lack implementations in C/C++:\n" +
					missingImplementations.stream().map(m -> "  - " + m).collect(Collectors.joining("\n")) +
					"\nCheck files in: " + getSourceFiles().getFiles();
			throw new RuntimeException(errorMsg);
		}

		getLogger().lifecycle("checkJniImplementation: SUCCESS. All " + declaredMethods.size() + " JNI methods are implemented.");
	}

	private boolean isCppSource(File file) {
		String name = file.getName().toLowerCase();
		return name.endsWith(".c")
				|| name.endsWith(".cc")
				|| name.endsWith(".cpp")
				|| name.endsWith(".cxx");
	}
}