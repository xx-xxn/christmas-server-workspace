import java.nio.file.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

class AddWardrobe {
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
            if (size.operand != 11) throw new IllegalStateException("Unexpected wardrobe version");
            size.operand = 20;
            add(cosmetic, initializer, array, "AURORA_TIARA", 11, "aurora_tiara", "오로라 티아라", "HEAD", 0.18, null);
            add(cosmetic, initializer, array, "FOX_EARS", 12, "fox_ears", "눈여우 귀", "HEAD", 0.18, null);
            add(cosmetic, initializer, array, "PINE_WREATH", 13, "pine_wreath", "솔방울 화관", "HEAD", 0.18, null);
            add(cosmetic, initializer, array, "COURIER_SATCHEL", 14, "courier_satchel", "겨울 우편 가방", "BACK", 0, null);
            add(cosmetic, initializer, array, "FROST_WINGS", 15, "frost_wings", "서리 날개", "BACK", 0, null);
            add(cosmetic, initializer, array, "HIKER_PACK", 16, "hiker_pack", "설산 등반 배낭", "BACK", 0, null);
            add(cosmetic, initializer, array, "GLACIER_BLADE", 17, "glacier_blade", "빙하 검", "TOOL", 0, "_SWORD");
            add(cosmetic, initializer, array, "EMBER_PICK", 18, "ember_pick", "잿불 곡괭이", "TOOL", 0, "_PICKAXE");
            add(cosmetic, initializer, array, "HOLLY_AXE", 19, "holly_axe", "호랑가시 도끼", "TOOL", 0, "_AXE");
            save(cosmetic, Path.of(args[1]));
        }
    }

    static void add(ClassNode cosmetic, MethodNode initializer, MethodNode array, String name,
                    int ordinal, String id, String label, String slot, double height, String toolType) {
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
        create.add(toolType == null ? new InsnNode(ACONST_NULL) : new LdcInsnNode(toolType));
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

