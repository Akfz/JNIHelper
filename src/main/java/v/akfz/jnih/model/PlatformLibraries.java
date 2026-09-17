package v.akfz.jnih.model;

import org.gradle.api.Action;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.model.ObjectFactory;
import javax.inject.Inject;

public abstract class PlatformLibraries {
	private final ConfigurableFileCollection win;
	private final ConfigurableFileCollection linux;
	private final ConfigurableFileCollection mac;

	@Inject
	public PlatformLibraries(ObjectFactory objects) {
		this.win = objects.fileCollection();
		this.linux = objects.fileCollection();
		this.mac = objects.fileCollection();
	}

	public ConfigurableFileCollection getWin() {
		return win;
	}

	public ConfigurableFileCollection getLinux() {
		return linux;
	}

	public ConfigurableFileCollection getMac() {
		return mac;
	}

	public void win(Action<? super ConfigurableFileCollection> action) {
		action.execute(win);
	}

	public void linux(Action<? super ConfigurableFileCollection> action) {
		action.execute(linux);
	}

	public void mac(Action<? super ConfigurableFileCollection> action) {
		action.execute(mac);
	}
}