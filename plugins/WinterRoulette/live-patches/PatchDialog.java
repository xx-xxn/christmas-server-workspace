import java.nio.file.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import static org.objectweb.asm.Opcodes.*;

class PatchDialog {
    public static void main(String[] args) throws Exception {
        try (var zip = new ZipFile(args[0])) {
            var entry = zip.getEntry("kr/xmas/roulette/WinterRoulette.class");
            var reader = new ClassReader(zip.getInputStream(entry).readAllBytes());
            var writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            String component = "net/kyori/adventure/text/Component";
            String body = "io/papermc/paper/registry/data/dialog/body/DialogBody";
            int[] matches = {0};
            reader.accept(new ClassVisitor(ASM9, writer) {
                @Override public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    var method = super.visitMethod(access, name, desc, signature, exceptions);
                    if (!name.equals("betting")) return method;
                    return new MethodVisitor(ASM9, method) {
                        boolean wheelFont;
                        @Override public void visitLdcInsn(Object value) {
                            if ("winterroulette:arcade".equals(value)) wheelFont = true;
                            super.visitLdcInsn(value);
                        }
                        @Override public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                            if (wheelFont && owner.equals(body) && name.equals("plainMessage")) {
                                wheelFont = false;
                                matches[0]++;
                                // Reserve space above the bitmap glyph inside the text widget.
                                super.visitLdcInsn("\n".repeat(6));
                                super.visitMethodInsn(INVOKESTATIC, component, "text", "(Ljava/lang/String;)Lnet/kyori/adventure/text/TextComponent;", true);
                                super.visitInsn(SWAP);
                                super.visitMethodInsn(INVOKEINTERFACE, component, "append", "(L" + component + ";)L" + component + ";", true);
                            }
                            super.visitMethodInsn(opcode, owner, name, desc, itf);
                        }
                    };
                }
            }, 0);
            if (matches[0] != 1) throw new IllegalStateException("Unexpected image section count " + matches[0]);
            Files.write(Path.of(args[1]), writer.toByteArray());
        }
    }
}
