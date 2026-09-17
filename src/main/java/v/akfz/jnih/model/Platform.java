package v.akfz.jnih.model;

public final class Platform {
	private Platform() {}

	public enum Os {
		LINUX("linux"),
		WINDOWS("windows"),
		MACOS("macos"),
		FREEBSD("freebsd");

		private final String id;

		Os(String id) {
			this.id = id;
		}

		public String getId() {
			return id;
		}
	}

	public enum Arch {
		X86_64("x86_64"),
		ARM64("arm64"),
		X86("x86"),
		RISCV64("riscv64"),
		PPC64LE("ppc64le");

		private final String id;

		Arch(String id) {
			this.id = id;
		}

		public String getId() {
			return id;
		}
	}

	public static Os getCurrentOs() {
		String os = System.getProperty("os.name").toLowerCase();

		if (os.contains("win")) {
			return Os.WINDOWS;
		}
		if (os.contains("mac") || os.contains("darwin")) {
			return Os.MACOS;
		}
		if (os.contains("freebsd")) {
			return Os.FREEBSD;
		}
		if (os.contains("nux") || os.contains("nix")) {
			return Os.LINUX;
		}

		throw new UnsupportedOperationException("Unsupported OS: " + os);
	}

	public static Arch getCurrentArch() {
		String arch = System.getProperty("os.arch").toLowerCase();

		if (arch.equals("amd64") || arch.equals("x86_64")) {
			return Arch.X86_64;
		}
		if (arch.equals("aarch64") || arch.equals("arm64")) {
			return Arch.ARM64;
		}
		if (arch.equals("x86") || arch.equals("i386") || arch.equals("i486") ||
				arch.equals("i586") || arch.equals("i686")) {
			return Arch.X86;
		}
		if (arch.equals("riscv64")) {
			return Arch.RISCV64;
		}
		if (arch.equals("ppc64le")) {
			return Arch.PPC64LE;
		}

		throw new UnsupportedOperationException("Unsupported architecture: " + arch);
	}

	public static String getFolderName(Os os, Arch arch) {
		return os.getId() + "-" + arch.getId();
	}

	public static String getCurrentFolder() {
		return getFolderName(getCurrentOs(), getCurrentArch());
	}

	public static Os detectFromExtension(String ext) {
		return switch (ext.toLowerCase()) {
			case ".so" -> Os.LINUX;
			case ".dll" -> Os.WINDOWS;
			case ".dylib" -> Os.MACOS;
			default -> throw new IllegalArgumentException("Unknown extension: " + ext);
		};
	}

	public static Arch getDefaultArch() {
		return Arch.X86_64;
	}
}