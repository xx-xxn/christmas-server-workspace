import java.nio.file.*;
import java.util.zip.ZipFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

class HookMenu {
    public static void main(String[] args) throws Exception {
        String owner = "kr/xmas/wardrobe/WinterWardrobe";
        String menu = "kr/xmas/wardrobe/ChestMenu";
        try (var jar = new ZipFile(args[0])) {
            var node = new ClassNode();
            new ClassReader(jar.getInputStream(jar.getEntry(owner + ".class")).readAllBytes()).accept(node, 0);
            var show = node.methods.stream().filter(m -> m.name.equals("show")).findFirst().orElseThrow();
            show.instructions.clear();
            show.tryCatchBlocks.clear();
            show.localVariables = null;
            show.visibleLocalVariableAnnotations = null;
            show.invisibleLocalVariableAnnotations = null;
            show.visitVarInsn(ALOAD, 0);
            show.visitVarInsn(ALOAD, 1);
            show.visitVarInsn(ALOAD, 2);
            show.visitMethodInsn(INVOKESTATIC, menu, "open", "(L" + owner + ";Lorg/bukkit/entity/Player;Ljava/lang/Object;)V", false);
            show.visitInsn(RETURN);
            show.visitMaxs(0, 3);
            var enable = node.methods.stream().filter(m -> m.name.equals("onEnable")).findFirst().orElseThrow();
            for (var point : enable.instructions.toArray()) {
                if (point.getOpcode() != RETURN) continue;
                var register = new InsnList();
                register.add(new VarInsnNode(ALOAD, 0));
                register.add(new MethodInsnNode(INVOKESTATIC, menu, "register", "(L" + owner + ";)V", false));
                enable.instructions.insertBefore(point, register);
            }
            var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            Files.write(Path.of(args[1]), writer.toByteArray());
        }
    }
}
