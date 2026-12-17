import com.android.tools.smali.baksmali.Baksmali;
import com.android.tools.smali.baksmali.BaksmaliOptions;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.MultiDexContainer;

import java.io.File;

public final class DexToSmali {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: DexToSmali <input.dex> <outDir>");
            System.exit(1);
        }
        File dexFile = new File(args[0]);
        File outDir = new File(args[1]);
        outDir.mkdirs();
        Opcodes opcodes = new Opcodes(35, -1);
        MultiDexContainer container = DexFileFactory.loadDexContainer(dexFile, opcodes);
        BaksmaliOptions opts = new BaksmaliOptions();
        opts.localsDirective = true;
        opts.debugInfo = false;
        for (Object nameObj : container.getDexEntryNames()) {
            var entry = container.getEntry((String) nameObj);
            if (entry != null) {
                Baksmali.disassembleDexFile((DexBackedDexFile) entry.getDexFile(), outDir, 4, opts);
            }
        }
        System.out.println("Disassembled " + dexFile + " -> " + outDir);
    }
}
