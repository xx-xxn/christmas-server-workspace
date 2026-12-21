import java.nio.file.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

class ExpandWardrobe {
    static final String OWNER = "kr/xmas/wardrobe/WinterWardrobe";
    static final String COSMETIC = OWNER + "$Cosmetic";
    static final String SLOT = OWNER + "$Slot";
    static final String TIER = OWNER + "$Tier";
    static String type(String name) { return "L" + name + ";"; }

    public static void main(String[] args) throws Exception {
        try (var jar = new ZipFile(args[0])) {
            var cosmetic = read(jar, COSMETIC);
            var initializer = method(cosmetic, "<clinit>");
            var array = method(cosmetic, "$values");
            var size = (IntInsnNode) java.util.Arrays.stream(array.instructions.toArray()).filter(i -> i.getOpcode() == BIPUSH).findFirst().orElseThrow();
            if (size.operand != 9) throw new IllegalStateException("Unexpected wardrobe version");
            size.operand = 11;
            add(cosmetic, initializer, array, "CRYSTAL_CROWN", 9, "amethyst_cluster", "자수정 왕관", "HEAD", 0.23);
            add(cosmetic, initializer, array, "SPIRIT_LANTERN", 10, "soul_lantern", "영혼 등불", "BACK", 0.0);
            save(cosmetic, Path.of(args[1], "Cosmetic.class"));

            var wardrobe = read(jar, OWNER);
            var model = method(wardrobe, "model");
            for (var insn : model.instructions.toArray()) {
                if (insn instanceof LdcInsnNode ldc && "winterwardrobe".equals(ldc.cst)) {
                    var namespace = new InsnList();
                    namespace.add(new VarInsnNode(ALOAD, 0));
                    namespace.add(new FieldInsnNode(GETFIELD, COSMETIC, "id", "Ljava/lang/String;"));
                    namespace.add(new MethodInsnNode(INVOKESTATIC, OWNER, "cosmeticNamespace", "(Ljava/lang/String;)Ljava/lang/String;", false));
                    model.instructions.insertBefore(ldc, namespace);
                    model.instructions.remove(ldc);
                }
            }
            var helper = new MethodNode(ACC_PRIVATE | ACC_STATIC, "cosmeticNamespace", "(Ljava/lang/String;)Ljava/lang/String;", null, null);
            var custom = new Label();
            helper.visitLdcInsn("amethyst_cluster");
            helper.visitLdcInsn("soul_lantern");
            helper.visitMethodInsn(INVOKESTATIC, "java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;", true);
            helper.visitVarInsn(ALOAD, 0);
            helper.visitMethodInsn(INVOKEINTERFACE, "java/util/Set", "contains", "(Ljava/lang/Object;)Z", true);
            helper.visitJumpInsn(IFEQ, custom);
            helper.visitLdcInsn("minecraft");
            helper.visitInsn(ARETURN);
            helper.visitLabel(custom);
            helper.visitFrame(F_SAME, 0, null, 0, null);
            helper.visitLdcInsn("winterwardrobe");
            helper.visitInsn(ARETURN);
            helper.visitMaxs(0, 0);
            wardrobe.methods.add(helper);
            save(wardrobe, Path.of(args[1], "Wardrobe.class"));
        }
    }

    static void add(ClassNode cosmetic, MethodNode initializer, MethodNode array, String name,
                    int ordinal, String id, String label, String slot, double height) {
        cosmetic.fields.add(new FieldNode(ACC_PUBLIC | ACC_STATIC | ACC_FINAL | ACC_ENUM, name, type(COSMETIC), null, null));
        var create = new InsnList();
        create.add(new TypeInsnNode(NEW, COSMETIC));
        create.add(new InsnNode(DUP));
        create.add(new LdcInsnNode(name));
        create.add(new IntInsnNode(BIPUSH, ordinal));
        create.add(new LdcInsnNode(id));
        create.add(new LdcInsnNode(label));
        create.add(new FieldInsnNode(GETSTATIC, SLOT, slot, type(SLOT)));
        create.add(new LdcInsnNode(height));
        create.add(new FieldInsnNode(GETSTATIC, TIER, "RARE", type(TIER)));
        create.add(new InsnNode(ACONST_NULL));
        create.add(new MethodInsnNode(INVOKESPECIAL, COSMETIC, "<init>", "(Ljava/lang/String;ILjava/lang/String;Ljava/lang/String;" + type(SLOT) + "D" + type(TIER) + "Ljava/lang/String;)V", false));
        create.add(new FieldInsnNode(PUTSTATIC, COSMETIC, name, type(COSMETIC)));
        for (var insn : initializer.instructions.toArray()) {
            if (insn instanceof MethodInsnNode call && call.name.equals("$values")) {
                initializer.instructions.insertBefore(call, create);
                break;
            }
        }
        var append = new InsnList();
        append.add(new InsnNode(DUP));
        append.add(new IntInsnNode(BIPUSH, ordinal));
        append.add(new FieldInsnNode(GETSTATIC, COSMETIC, name, type(COSMETIC)));
        append.add(new InsnNode(AASTORE));
        array.instructions.insertBefore(java.util.Arrays.stream(array.instructions.toArray()).filter(i -> i.getOpcode() == ARETURN).findFirst().orElseThrow(), append);
    }

    static ClassNode read(ZipFile jar, String name) throws Exception {
        var node = new ClassNode();
        new ClassReader(jar.getInputStream(jar.getEntry(name + ".class")).readAllBytes()).accept(node, 0);
        return node;
    }

    static MethodNode method(ClassNode node, String name) {
        return node.methods.stream().filter(method -> method.name.equals(name)).findFirst().orElseThrow();
    }

    static void save(ClassNode node, Path path) throws Exception {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        Files.write(path, writer.toByteArray());
    }
}
