import java.nio.file.*;
import java.util.zip.ZipFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

class HookDice {
    public static void main(String[] args) throws Exception {
        String owner = "kr/xmas/roulette/WinterRoulette";
        try (var jar = new ZipFile(args[0])) {
            var node = new ClassNode();
            new ClassReader(jar.getInputStream(jar.getEntry(owner + ".class")).readAllBytes()).accept(node, 0);
            var enable = node.methods.stream().filter(m -> m.name.equals("onEnable")).findFirst().orElseThrow();
            var end = enable.instructions.getLast();
            while (end.getOpcode() != RETURN) end = end.getPrevious();
            var register = new InsnList();
            register.add(new VarInsnNode(ALOAD, 0));
            register.add(new MethodInsnNode(INVOKESTATIC, "kr/xmas/roulette/DiceGame", "register", "(L" + owner + ";)V", false));
            enable.instructions.insertBefore(end, register);
            var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            Files.write(Path.of(args[1]), writer.toByteArray());
        }
    }
}
