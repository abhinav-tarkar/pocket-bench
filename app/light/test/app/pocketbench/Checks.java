package app.pocketbench;

import java.io.File;
import java.nio.file.Files;

/** Checks the rules that decide which addresses, files and names are allowed. Runs on a computer: scripts/java-test.sh */
public final class Checks {
    private static int n;

    private static void eq(Object got, Object want) {
        n++;
        if (!String.valueOf(got).equals(String.valueOf(want))) throw new AssertionError("got " + got + ", wanted " + want);
    }

    public static void main(String[] a) throws Exception {
        // links from outside can only name a tool
        eq(Links.hash("pocketbench://tool/image-text"), "#image-text");
        for (String s : new String[] {"pocketbench://tool/a';alert(1)//", "pocketbench://tool/", "pocketbench://tool/a/b", "https://evil.example/#x", "javascript:alert(1)", ""}) eq(Links.hash(s), "");
        eq(Links.hash((String) null), "");
        // files from other apps: never our own private ones, also not in disguise
        String me = "app.pocketbench";
        for (String s : new String[] {me, me + ".shots", "10@" + me + ".shots", "0@" + me, "a@b@" + me + ".shots", "", "10@"}) eq(Inbox.foreign(s, me), false);
        eq(Inbox.foreign((String) null, me), false);
        for (String s : new String[] {"media", "com.whatsapp.provider.media", "0@com.android.externalstorage.documents", "app.pocketbenchother.files"}) eq(Inbox.foreign(s, me), true);
        // names of saved files cannot leave the folder or hide
        eq(Native.tidy("../../etc/passwd"), "-..-etc-passwd");
        eq(Native.tidy(".hidden"), "hidden");
        eq(Native.tidy("a/b:c?.pdf"), "a-b-c-.pdf");
        eq(Native.tidy("a\u0000\nb.pdf"), "a-b.pdf");
        eq(Native.tidy(null), "file");
        eq(Native.tidy("..."), "file");
        eq(Native.tidy("\u0939\u093f\u0902\u0926\u0940 \u092c\u093f\u0932.pdf"), "\u0939\u093f\u0902\u0926\u0940 \u092c\u093f\u0932.pdf");
        String l = Native.tidy(new String(new char[300]).replace('\0', 'x') + ".pdf");
        eq(l.length(), 120);
        eq(l.endsWith(".pdf"), true);
        File d = Files.createTempDirectory("t").toFile();
        for (String s : new String[] {"a.pdf", "a (1).pdf"}) eq(new File(d, s).createNewFile(), true);
        eq(Native.free(d, "a.pdf").getName(), "a (2).pdf");
        // addresses inside the app
        for (String s : new String[] {"/index.html", "/lib/figtree-latin-wght-normal.woff2", "/tools.js"}) eq(s.matches(Shell.PATH), true);
        for (String s : new String[] {"/../x", "/lib/../../x", "/.git", "//x", "/a/", "/a%2f"}) eq(s.matches(Shell.PATH), false);
        System.out.println(n + " address and file-name checks passed");
    }
}
