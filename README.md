# JNI Helper

Gradle plugin for building, packaging, and running Java JNI native libraries.

## Installation

```groovy
plugins {
    id 'io.github.Akfz.jnih' version '1.1.0'
}
```

JNI Helper applies the `java-library` plugin automatically.

## Quick Start

```groovy
jni {
    buildNative {
        workingDir = layout.projectDirectory.dir("src/main/cpp")
        executable = "sh"
        args = [
            "-c",
            "cmake -S . -B build && cmake --build build"
        ]
    }

    packageNative {
        jar.libraries.from(
            layout.projectDirectory.file("src/main/cpp/build/libmytest.so")
        )

        run.libraries.from(
            layout.projectDirectory.file("src/main/cpp/build/libmytest.so")
        )
    }
}
```

For a complete working example, see the [JNI Helper Template](https://github.com/Akfz/JavaNativeHelperTemplate).

## Features

* Automatic JNI header generation during `compileJava`
* Local native builds using any external command
* Docker-based native builds
* Cross-compilation targets
* Per-platform JDK headers for cross-compilation
* Native library packaging with per-platform architecture overrides
* OS and architecture detection
* Automatic `java.library.path` configuration for `JavaExec`
* JNI implementation validation
* Platform-specific JAR tasks
* Configuration-cache and build-cache friendly

## Configuration

### Native Build

```groovy
jni {
    buildNative {
        enabled = true
        workingDir = layout.projectDirectory.dir("src/main/cpp")
        executable = "make"
        args = ["-j"]
    }
}
```

`buildNative` executes the configured command from `workingDir`.

The default executable is `make`.

### Docker Build

```groovy
jni {
    dockerBuild {
        enabled = true
        imageName = "ubuntu:22.04"

        setupCommand =
            "apt-get update && apt-get install -y build-essential cmake"

        buildCommand =
            "cmake -S . -B build && cmake --build build"
    }
}
```

The container receives:

```text
/workspace  - native source directory (read-write; in-tree builds like `cmake -B build` work)
/headers    - generated JNI headers (read-only)
/output     - build output directory
```

Docker is disabled by default.

After the build, files in `/output` and `/workspace` are chowned back to the host
owner of the source directory (best effort), so local rebuilds don't hit
root-owned artifacts. The build's exit code is preserved.

### Cross Compilation

Named cross-compilation targets are available through `crossCompile`:

```groovy
jni {
    crossCompile {
        windows {
            enabled = true
            target = "windows"
            workingDir = layout.projectDirectory.dir("src/main/cpp")
            executable = "x86_64-w64-mingw32-g++"
            args = [
                "-shared",
                "-o",
                "build-win/mytest.dll",
                "mynative.cpp"
            ]
        }
    }
}
```

This creates:

```bash
./gradlew buildNativeCrossWindows
```

Cross-compilation tasks expose two environment variables to the build command:

* `CROSS_JNI_INCLUDE_DIRS` — JNI include dirs from the configured JDK paths,
  separated by `;` (CMake list format, usable directly in `foreach`).
* `JNI_OUTPUT_DIR` — the declared output directory for this target
  (`build/native-cross-output/<name>/`), if you want to build into it.

### JDK Paths

```groovy
jni {
    jdks {
        windows = layout.projectDirectory.dir("java/winjava")
        linux = layout.projectDirectory.dir("java/linuxjava")
        macos = layout.projectDirectory.dir("java/macjava")
    }
}
```

The expected JDK layout is:

```text
java/winjava/
└── include/
    ├── jni.h
    └── win32/
        └── jni_md.h
```

The JDK is used only for JNI headers and is not packaged into the JAR.

## Native Libraries

Libraries can be configured separately for packaging and local execution:

```groovy
jni {
    packageNative {
        jar {
            libraries.from("build/libmytest.so")
        }

        run {
            libraries.from("build/libmytest.so")
        }
    }
}
```

Libraries can also be assigned explicitly to a platform:

```groovy
jni {
    packageNative {
        jar {
            platform {
                win {
                    from("build/mytest.dll")
                }

                linux {
                    from("build/libmytest.so")
                }

                mac {
                    from("build/libmytest.dylib")
                }
            }
        }
    }
}
```

Explicit platform blocks default to `x86_64` (cross-compilation semantics) and
accept an architecture override:

```groovy
jni {
    packageNative {
        jar {
            platform {
                macArch = 'arm64'
                mac { from("build/libmytest.dylib") }
            }
        }
    }
}
```

Available overrides: `winArch`, `linuxArch`, `macArch`.

Libraries can also come from a dependency notation (resolved through a detached
configuration):

```groovy
jni {
    packageNative {
        jar {
            dependency("org.example:my-native:1.0")
        }
    }
}
```

For automatically detected libraries:

```text
.so, .so.N -> Linux
.dll       -> Windows
.dylib,
.jnilib    -> macOS
```

Automatically detected libraries are assigned the **build host's architecture**
(`os.arch`). On x86_64 machines this matches the previous `x86_64` default; on
arm64 machines the jar is now labeled correctly. Unknown extensions are skipped
with a warning.

## Native Library Layout

Packaged libraries use:

```text
native/<os>-<architecture>/
```

For example:

```text
native/
├── linux-x86_64/
│   └── libmytest.so
├── windows-x86_64/
│   └── mytest.dll
└── macos-arm64/
    └── libmytest.dylib
```

Supported architectures:

* `x86_64`
* `arm64`
* `arm32`
* `x86`
* `riscv64`
* `ppc64le`

Supported operating systems:

* `linux`
* `windows`
* `macos`
* `freebsd`

## JavaExec

JNI Helper automatically configures `java.library.path` for Gradle `JavaExec` tasks.

```groovy
tasks.register("runNative", JavaExec) {
    classpath = sourceSets.main.runtimeClasspath
    mainClass = "com.example.Main"
}
```

The library directory is selected using the current OS and architecture.

Java code can use the standard JNI API:

```java
System.loadLibrary("mytest");
```

## JNI Validation

The plugin provides:

```bash
./gradlew checkJniImplementation
```

The task checks generated JNI headers against C/C++ source files. Comments and
string literals are ignored, so commented-out implementations don't count.

Supported native source extensions:

```text
.c
.cc
.cpp
.cxx
```

Notes:

* Implementations found only in comments/strings produce a warning (they would
  fail at runtime).
* If `RegisterNatives` is used, missing static implementations are reported as a
  warning — dynamic registration cannot be verified statically.
* C++ files with JNI definitions but no visible `extern "C"` linkage (directly or
  via the generated header) produce a warning about possible symbol mangling.

The validation task is also added to the standard `build` lifecycle.

## Tasks

| Task                     | Description                                             |
| ------------------------ | ------------------------------------------------------- |
| `compileJava`            | Compiles Java sources and generates JNI headers         |
| `buildNative`            | Runs the local native build                             |
| `buildNativeDocker`      | Runs the native build inside Docker                     |
| `buildNativeCross<Name>` | Runs a named cross-compilation target                   |
| `checkJniImplementation` | Checks JNI declarations against native sources          |
| `packageNative`          | Packages native libraries                               |
| `jarWin`                 | Creates the Windows-specific JAR (all architectures)    |
| `jarLinux`               | Creates the Linux-specific JAR (all architectures)      |
| `jarMac`                 | Creates the macOS-specific JAR (all architectures)      |
| `nativeInfo`             | Prints detected OS, architecture, and JNI configuration |

## Generated Files

JNI headers (main / test):

```text
build/generated/jni-headers/
build/generated/jni-headers-test/
```

Packaged native libraries (owned by `packageNative`):

```text
build/natives/
```

Copied into resources by `processResources`:

```text
build/resources/main/native/
```

Runtime native libraries:

```text
build/native-run/
```

Docker build output:

```text
build/native-docker-output/
```

Cross-compilation output:

```text
build/native-cross-output/
```

## Native Info

Use:

```bash
./gradlew nativeInfo
```

to display the detected:

* operating system;
* CPU architecture;
* platform folder;
* JVM bitness;
* JNI header output directory.

## Compatibility

1.1.0 is fully compatible with the 1.0.1 DSL — no configuration changes required.
Fixed compared to 1.0.1:

* `jarMac` is no longer always empty; platform JARs include every architecture
  folder of their OS.
* Auto-detected libraries are labeled with the real host architecture.
* The documented Docker example works (`/workspace` is read-write).
* `dependency(...)` resolves actual artifact files.
* Configuration cache is supported; `packageNative` is up-to-date-aware and
  removes stale libraries.
* JNI headers are a declared `compileJava` output (restored from the build cache).

## Template

A complete example project with CMake, JNI, Docker, and MinGW cross-compilation is available here:

[JavaNativeHelperTemplate](https://github.com/Akfz/JavaNativeHelperTemplate)