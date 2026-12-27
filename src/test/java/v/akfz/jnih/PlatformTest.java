package v.akfz.jnih;

import org.junit.Test;
import v.akfz.jnih.model.Platform;

import static org.junit.Assert.*;

public class PlatformTest {

    @Test public void detectsVersionedSo() {
        assertEquals(Platform.Os.LINUX, Platform.detectFromExtension(".so"));
        assertEquals(Platform.Os.LINUX, Platform.detectFromExtension(".so.1"));
        assertEquals(Platform.Os.LINUX, Platform.detectFromExtension(".so.1.2"));
    }

    @Test public void detectsOtherExtensions() {
        assertEquals(Platform.Os.WINDOWS, Platform.detectFromExtension(".dll"));
        assertEquals(Platform.Os.MACOS, Platform.detectFromExtension(".dylib"));
        assertEquals(Platform.Os.MACOS, Platform.detectFromExtension(".jnilib"));
    }

    @Test public void unknownExtensionIsNull() {
        assertNull(Platform.detectFromExtension(".jar"));
        assertNull(Platform.detectFromExtension(""));
    }

    @Test public void archFromIdRoundTrip() {
        for (Platform.Arch arch : Platform.Arch.values()) {
            assertEquals(arch, Platform.archFromId(arch.getId()));
        }
        assertEquals(Platform.Arch.ARM64, Platform.archFromId("ARM64"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void archFromIdRejectsUnknown() {
        Platform.archFromId("sparc");
    }

    @Test public void folderName() {
        assertEquals("macos-arm64", Platform.getFolderName(Platform.Os.MACOS, Platform.Arch.ARM64));
    }
}