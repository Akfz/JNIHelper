package v.akfz.jnih;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import v.akfz.jnih.model.Platform;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.Assert.*;

public class JniHelperFunctionalTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private File projectDir;

    private void write(String path, String content) throws IOException {
        File f = new File(projectDir, path);
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), content);
    }

    private void fakeLib(String path) throws IOException {
        write(path, "not really a library, but packageNative only copies files");
    }

    /** projectDir is created FIRST, then libs — ordering can no longer be wrong. */
    private void fixture(String jniDsl, String... libs) throws IOException {
        projectDir = tmp.newFolder();
        write("settings.gradle", "rootProject.name = 'fixture'\n");
        write("build.gradle",
                "plugins { id 'io.github.Akfz.jnih' }\n" +
                        "jni {\n" +
                        "  buildNative { enabled = false }\n" +
                        jniDsl + "\n}\n");
        write("src/main/java/demo/Demo.java", "package demo; public class Demo {}\n");
        for (String lib : libs) fakeLib(lib);
    }

    private BuildResult run(String... args) {
        return GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(args)
                .forwardOutput()
                .build();
    }

    private Set<String> jarEntries(String jarPath) throws IOException {
        Set<String> entries = new HashSet<>();
        try (ZipFile zip = new ZipFile(new File(projectDir, jarPath))) {
            Enumeration<? extends ZipEntry> e = zip.entries();
            while (e.hasMoreElements()) entries.add(e.nextElement().getName());
        }
        return entries;
    }

    private String hostFolder(Platform.Os os) {
        return Platform.getFolderName(os, Platform.getCurrentArch());
    }

    @Test public void registersAllExpectedTasks() throws IOException {
        fixture("");
        String out = run("tasks").getOutput();
        for (String task : new String[]{"buildNative", "buildNativeDocker", "packageNative",
                "checkJniImplementation", "jarWin", "jarLinux", "jarMac", "nativeInfo"}) {
            assertTrue("task missing: " + task, out.contains(task));
        }
    }

    @Test public void jarLayoutAndDocumentedResourcesPath() throws IOException {
        fixture("  packageNative { jar { libraries.from('libs/libmytest.so', 'libs/mytest.dll', 'libs/libmytest.dylib') } }",
                "libs/libmytest.so", "libs/mytest.dll", "libs/libmytest.dylib");
        run("jar");

        Set<String> entries = jarEntries("build/libs/fixture.jar");
        assertTrue("linux entry", entries.contains("native/" + hostFolder(Platform.Os.LINUX) + "/libmytest.so"));
        assertTrue("windows entry", entries.contains("native/" + hostFolder(Platform.Os.WINDOWS) + "/mytest.dll"));
        assertTrue("macos entry", entries.contains("native/" + hostFolder(Platform.Os.MACOS) + "/libmytest.dylib"));
        assertTrue("resources path", new File(projectDir,
                "build/resources/main/native/" + hostFolder(Platform.Os.LINUX) + "/libmytest.so").exists());
    }

    @Test public void platformArchKnobAndJarMacNotEmpty() throws IOException {
        fixture("  packageNative { jar { platform { macArch = 'arm64'; mac { from('libs/libmytest.dylib') } } } }",
                "libs/libmytest.dylib");
        run("jarMac");
        Set<String> e = jarEntries("build/libs/fixture-mac.jar");
        assertTrue("jarMac entries: " + e, e.contains("native/macos-arm64/libmytest.dylib"));
    }

    @Test public void platformDefaultStaysX8664() throws IOException {
        fixture("  packageNative { jar { platform { win { from('libs/mytest.dll') } } } }",
                "libs/mytest.dll");
        run("jarWin");
        Set<String> e = jarEntries("build/libs/fixture-win.jar");
        assertTrue("jarWin entries: " + e, e.contains("native/windows-x86_64/mytest.dll"));
    }

    @Test public void javaExecGetsLibraryPath() throws IOException {
        fixture("  packageNative { run { libraries.from('libs/libmytest.so') } }",
                "libs/libmytest.so");
        write("src/main/java/demo/Demo.java",
                "package demo; public class Demo { public static void main(String[] a) throws Exception {" +
                        "java.nio.file.Files.writeString(java.nio.file.Path.of(\"libpath.txt\")," +
                        "System.getProperty(\"java.library.path\")); } }\n");
        write("build.gradle", new String(Files.readAllBytes(new File(projectDir, "build.gradle").toPath()))
                + "\ntasks.register('printLibPath', JavaExec) {\n" +
                "  classpath = sourceSets.main.runtimeClasspath\n" +
                "  mainClass = 'demo.Demo'\n}\n");
        run("printLibPath");
        String libPath = Files.readString(new File(projectDir, "libpath.txt").toPath());
        assertTrue("expected native-run/" + Platform.getCurrentFolder() + " in: " + libPath,
                libPath.contains("native-run/" + Platform.getCurrentFolder()));
    }

    @Test public void packageNativeIsUpToDateOnSecondRun() throws IOException {
        fixture("  packageNative { jar { libraries.from('libs/libmytest.so') } }", "libs/libmytest.so");
        run("packageNative");
        BuildResult second = run("packageNative");
        assertEquals(TaskOutcome.UP_TO_DATE, second.task(":packageNative").getOutcome());
    }

    @Test public void configurationCacheReused() throws IOException {
        fixture("  packageNative { jar { libraries.from('libs/libmytest.so') } }", "libs/libmytest.so");
        run("packageNative", "--configuration-cache");
        BuildResult second = run("packageNative", "--configuration-cache");
        assertTrue(second.getOutput().contains("Reusing configuration cache"));
    }

    @Test public void staleLibrariesAreRemoved() throws IOException {
        fixture("  packageNative { jar { libraries.from('libs/liba.so', 'libs/libb.so') } }",
                "libs/liba.so", "libs/libb.so");
        run("packageNative");
        String folder = "build/natives/native/" + hostFolder(Platform.Os.LINUX);
        assertTrue("liba should exist after first run", new File(projectDir, folder + "/liba.so").exists());

        write("build.gradle",
                "plugins { id 'io.github.Akfz.jnih' }\n" +
                        "jni {\n" +
                        "  buildNative { enabled = false }\n" +
                        "  packageNative { jar { libraries.from('libs/libb.so') } }\n}\n");
        run("packageNative");
        assertFalse("liba should be removed", new File(projectDir, folder + "/liba.so").exists());
        assertTrue("libb should exist", new File(projectDir, folder + "/libb.so").exists());
    }

    @Test public void dependencyNotationResolvesArtifact() throws IOException {
        projectDir = tmp.newFolder();
        write("settings.gradle", "rootProject.name = 'fixture'\n");
        write("repo/test/lib/1.0/lib-1.0.pom",
                "<project><modelVersion>4.0.0</modelVersion><groupId>test</groupId>" +
                        "<artifactId>lib</artifactId><version>1.0</version><packaging>so</packaging></project>");
        fakeLib("repo/test/lib/1.0/lib-1.0.so");
        write("src/main/java/demo/Demo.java", "package demo; public class Demo {}\n");
        write("build.gradle",
                "plugins { id 'io.github.Akfz.jnih' }\n" +
                        "repositories { maven { url = uri('repo') } }\n" +
                        "jni {\n" +
                        "  buildNative { enabled = false }\n" +
                        "  packageNative { jar { dependency 'test:lib:1.0' } }\n" +
                        "}\n");
        run("packageNative");
        assertTrue(new File(projectDir,
                "build/natives/native/" + hostFolder(Platform.Os.LINUX) + "/lib-1.0.so").exists());
    }
}