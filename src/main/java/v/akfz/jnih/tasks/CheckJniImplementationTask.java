package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.*;
import org.gradle.work.DisableCachingByDefault;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@DisableCachingByDefault(because = "Validation task with no cacheable outputs")
public abstract class CheckJniImplementationTask extends DefaultTask {

	@InputDirectory @Optional @PathSensitive(PathSensitivity.RELATIVE)
	public abstract DirectoryProperty getHeaderDir();

	@InputFiles @PathSensitive(PathSensitivity.RELATIVE)
	public abstract ConfigurableFileCollection getSourceFiles();

	@InputFiles @Optional @SkipWhenEmpty
	@PathSensitive(PathSensitivity.RELATIVE)
	public abstract ConfigurableFileCollection getHeaderFiles();

	private static final Pattern HEADER_PATTERN =
			Pattern.compile("JNIEXPORT\\s+\\w+\\s+JNICALL\\s+(Java_\\w+)\\s*\\(");

	@TaskAction
	public void check() throws Exception {
		File headerDir = getHeaderDir().getAsFile().getOrNull();
		if (headerDir == null || !headerDir.exists()) {
			getLogger().info("checkJniImplementation skipped: no headers generated yet.");
			return;
		}

		List<String> declaredMethods = new ArrayList<>();
		List<String> headerNames = new ArrayList<>();
		try (Stream<Path> paths = Files.walk(headerDir.toPath())) {
			paths.filter(p -> p.toString().endsWith(".h")).forEach(path -> {
				try {
					headerNames.add(path.getFileName().toString());
					String content = Files.readString(path);
					var matcher = HEADER_PATTERN.matcher(content);
					while (matcher.find()) {
						declaredMethods.add(matcher.group(1));
					}
				} catch (Exception e) {
					throw new RuntimeException("Failed to read header: " + path, e);
				}
			});
		}

		if (declaredMethods.isEmpty()) {
			getLogger().info("checkJniImplementation: no JNI methods found in headers.");
			return;
		}

		StringBuilder raw = new StringBuilder();
		List<File> cppFiles = getSourceFiles().getFiles().stream()
				.filter(this::isCppSource).collect(Collectors.toList());
		for (File f : cppFiles) {
			try {
				raw.append(Files.readString(f.toPath())).append('\n');
			} catch (Exception e) {
				getLogger().warn("Cannot read native source: " + f);
			}
		}
		String rawAll = raw.toString();
		String strippedAll = stripCommentsAndStrings(rawAll);

		boolean usesRegisterNatives = strippedAll.contains("RegisterNatives");

		List<String> missing = new ArrayList<>();
		List<String> commentedOnly = new ArrayList<>();
		for (String methodName : declaredMethods) {
			Pattern implPattern = Pattern.compile(
					"JNIEXPORT\\s+\\w+\\s+JNICALL\\s+" + Pattern.quote(methodName) + "\\s*\\(");
			if (!implPattern.matcher(strippedAll).find()) {
				if (implPattern.matcher(rawAll).find()) {
					commentedOnly.add(methodName);
				} else {
					missing.add(methodName);
				}
			}
		}

		if (!commentedOnly.isEmpty()) {
			getLogger().warn("JNI implementations found only in comments/strings (will fail at runtime):\n"
					+ commentedOnly.stream().map(m -> "  - " + m).collect(Collectors.joining("\n")));
		}

		if (!missing.isEmpty()) {
			if (usesRegisterNatives) {
				getLogger().warn("RegisterNatives detected; cannot statically verify:\n"
						+ missing.stream().map(m -> "  - " + m).collect(Collectors.joining("\n")));
			} else {
				throw new RuntimeException("JNI Implementation Check Failed!\n"
						+ "The following native methods are declared in Java but lack implementations in C/C++:\n"
						+ missing.stream().map(m -> "  - " + m).collect(Collectors.joining("\n"))
						+ "\nCheck files in: " + getSourceFiles().getFiles());
			}
		}

		for (File f : cppFiles) {
			String name = f.getName().toLowerCase();
			if (!(name.endsWith(".cpp") || name.endsWith(".cc") || name.endsWith(".cxx"))) continue;
			String content;
			try {
				content = stripCommentsAndStrings(Files.readString(f.toPath()));
			} catch (Exception e) {
				continue;
			}
			if (!Pattern.compile("Java_\\w+\\s*\\(").matcher(content).find()) continue;
			boolean hasExternC = content.contains("extern \"C\"");
			boolean includesGeneratedHeader = headerNames.stream().anyMatch(content::contains);
			if (!hasExternC && !includesGeneratedHeader) {
				getLogger().warn("Possible missing extern \"C\" linkage in " + f.getName()
						+ " (symbols may be mangled; include the generated header or wrap definitions).");
			}
		}

		getLogger().lifecycle("checkJniImplementation: OK (" + declaredMethods.size() + " JNI methods checked).");
	}

	private boolean isCppSource(File file) {
		String name = file.getName().toLowerCase();
		return name.endsWith(".c") || name.endsWith(".cc")
				|| name.endsWith(".cpp") || name.endsWith(".cxx");
	}

	static String stripCommentsAndStrings(String s) {
		StringBuilder out = new StringBuilder(s.length());
		int i = 0, n = s.length();
		while (i < n) {
			char c = s.charAt(i);
			if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') {
				while (i < n && s.charAt(i) != '\n') i++;
			} else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
				i += 2;
				while (i + 1 < n && !(s.charAt(i) == '*' && s.charAt(i + 1) == '/')) i++;
				i = Math.min(i + 2, n);
				out.append(' ');
			} else if (c == '"' || c == '\'') {
				char quote = c;
				i++;
				while (i < n) {
					char d = s.charAt(i);
					if (d == '\\') { i += 2; continue; }
					i++;
					if (d == quote) break;
				}
				out.append(quote).append(quote);
			} else {
				out.append(c);
				i++;
			}
		}
		return out.toString();
	}
}