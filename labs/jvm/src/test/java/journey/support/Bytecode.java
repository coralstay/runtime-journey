package journey.support;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.util.List;

/**
 * 도구: 메서드의 바이트코드 명령 목록을 읽는다. {@code javap -c}가 보여 주는 것과 같다.
 * JDK 24부터 정식 API인 java.lang.classfile 을 쓴다.
 *
 * <pre>{@code
 * List<Opcode> ops = Bytecode.opcodesOf(Add.class, "add");   // [ILOAD_0, ILOAD_1, IADD, IRETURN]
 * }</pre>
 */
public final class Bytecode {

  private Bytecode() {}

  public static List<Opcode> opcodesOf(Class<?> type, String methodName) throws IOException {
    String resource = "/" + type.getName().replace('.', '/') + ".class";
    try (InputStream in = type.getResourceAsStream(resource)) {
      ClassModel model = ClassFile.of().parse(in.readAllBytes());
      MethodModel method = model.methods().stream()
          .filter(m -> m.methodName().equalsString(methodName))
          .findFirst()
          .orElseThrow(() -> new IllegalArgumentException("메서드 없음: " + methodName));
      return method.code().orElseThrow().elementStream()
          .filter(Instruction.class::isInstance)
          .map(e -> ((Instruction) e).opcode())
          .toList();
    }
  }
}
