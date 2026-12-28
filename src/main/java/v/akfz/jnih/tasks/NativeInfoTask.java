package v.akfz.jnih.tasks;

import org.gradle.api.DefaultTask;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import v.akfz.jnih.model.Platform;

@DisableCachingByDefault(because = "Prints platform information; has no outputs")
public abstract class NativeInfoTask extends DefaultTask {

	@Input @Optional
	public abstract Property<String> getHeaderOutputPath();

	@TaskAction
	public void showInfo() {
		getLogger().lifecycle("");
		getLogger().lifecycle("Native Library Info");
		getLogger().lifecycle("----------------------------------------");
		getLogger().lifecycle("OS:             " + Platform.getCurrentOs().getId());
		getLogger().lifecycle("Architecture:   " + Platform.getCurrentArch().getId());
		getLogger().lifecycle("Current folder: " + Platform.getCurrentFolder());
		getLogger().lifecycle("JVM bitness:    " + System.getProperty("sun.arch.data.model") + "-bit");
		getLogger().lifecycle("");
		getLogger().lifecycle("Configuration:");
		getLogger().lifecycle("  Header output:  " + getHeaderOutputPath().getOrElse("(not set)"));
		getLogger().lifecycle("");
	}
}