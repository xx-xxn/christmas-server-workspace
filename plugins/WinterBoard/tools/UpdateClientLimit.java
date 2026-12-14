/* Rebuild the size-only client hotfix from the original 1.0.0 JAR.
 * java UpdateClientLimit original.jar Gif.class fabric.mod.json output.jar
 * Requires ASM 9 on the Java compiler/runtime classpath.
 * A full Gradle build of the updated client source produces the same limit.
 */
import java.nio.file.*;
import java.util.zip.*;
import org.objectweb.asm.*;

public class UpdateClientLimit {
    public static void main(String[] args) throws Exception {
        int[] changed = {0};
        try (ZipFile input = new ZipFile(args[0]); ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(Path.of(args[3])))) {
            var entries = input.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                byte[] bytes = input.getInputStream(entry).readAllBytes();
                if (entry.getName().equals("kr/xmas/board/BoardClient.class")) {
                    ClassWriter writer = new ClassWriter(0);
                    new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9, writer) {
                        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                            return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                                public void visitLdcInsn(Object value) {
                                    if (name.equals("receiveGif") && Integer.valueOf(524288).equals(value)) {
                                        changed[0]++;
                                        value = 2097152;
                                    }
                                    super.visitLdcInsn(value);
                                }
                            };
                        }
                    }, 0);
                    bytes = writer.toByteArray();
                } else if (entry.getName().equals("kr/xmas/board/Gif.class")) bytes = Files.readAllBytes(Path.of(args[1]));
                else if (entry.getName().equals("fabric.mod.json")) bytes = Files.readAllBytes(Path.of(args[2]));
                output.putNextEntry(new ZipEntry(entry.getName()));
                output.write(bytes);
                output.closeEntry();
            }
        }
        if (changed[0] != 1) {
            Files.deleteIfExists(Path.of(args[3]));
            throw new IllegalStateException("Expected exactly one client size guard, got " + changed[0]);
        }
    }
}
