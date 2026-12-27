package v.akfz.jnih.model;

import org.gradle.api.Action;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.Property;
import javax.inject.Inject;

public abstract class PlatformLibraries {
	private final ConfigurableFileCollection win;
	private final ConfigurableFileCollection linux;
	private final ConfigurableFileCollection mac;
	private final Property<String> winArch;
	private final Property<String> linuxArch;
	private final Property<String> macArch;

	@Inject
	public PlatformLibraries(ObjectFactory objects) {
		this.win = objects.fileCollection();
		this.linux = objects.fileCollection();
		this.mac = objects.fileCollection();
		this.winArch = objects.property(String.class).convention("x86_64");
		this.linuxArch = objects.property(String.class).convention("x86_64");
		this.macArch = objects.property(String.class).convention("x86_64");
	}

	public ConfigurableFileCollection getWin() { return win; }
	public ConfigurableFileCollection getLinux() { return linux; }
	public ConfigurableFileCollection getMac() { return mac; }

	public Property<String> getWinArch() { return winArch; }
	public Property<String> getLinuxArch() { return linuxArch; }
	public Property<String> getMacArch() { return macArch; }

	public void winArch(String value) { winArch.set(value); }
	public void linuxArch(String value) { linuxArch.set(value); }
	public void macArch(String value) { macArch.set(value); }

	public void win(Action<? super ConfigurableFileCollection> action) { action.execute(win); }
	public void linux(Action<? super ConfigurableFileCollection> action) { action.execute(linux); }
	public void mac(Action<? super ConfigurableFileCollection> action) { action.execute(mac); }
}