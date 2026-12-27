import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
/** Build-only adapter: select one Go JNI runtime per Android process. */
public final class PsiphonRuntimeTool {
 public static void main(String[] args)throws Exception{
  ClassReader reader=new ClassReader(Files.readAllBytes(Path.of(args[0])));ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);int[] replaced={0};
  reader.accept(new ClassVisitor(Opcodes.ASM7,writer){@Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){return new MethodVisitor(Opcodes.ASM7,super.visitMethod(access,name,desc,signature,exceptions)){
   @Override public void visitLdcInsn(Object value){if(name.equals("<clinit>")&&"kvpnengine".equals(value)){super.visitMethodInsn(Opcodes.INVOKESTATIC,"com/kvpn/app/GoRuntimeLibrary","name","()Ljava/lang/String;",false);replaced[0]++;}else super.visitLdcInsn(value);}
  };}},0);if(replaced[0]!=1)throw new IllegalStateException("Unexpected Go runtime initializer");Files.write(Path.of(args[1]),writer.toByteArray());
 }
}
