package journey.q02;

import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Q02 테스트 껍데기. 시작할 때 @Disabled 줄을 지운다. 테스트 이름이 확인할 내용이고, 본문은 직접 작성한다.
 * 도구: journey.support.Bytecode.opcodesOf(Add.class, "add")
 */
@Disabled("Q02를 시작할 때 이 줄을 지운다")
class AddTest {

  @Test
  @DisplayName("add(2, 3) 은 5")
  void addsTwoInts() {
    fail("TODO(Q02) 직접 작성");
  }

  @Test
  @DisplayName("JVMS 6.5: add 의 바이트코드에는 iadd 가 있다")
  void bytecodeUsesIadd() {
    // 힌트: opcodesOf(...) 결과에 Opcode.IADD 가 들어 있는지
    fail("TODO(Q02) 직접 작성");
  }

  @Test
  @DisplayName("JLS 15.18.2: int 덧셈은 넘치면 감싼다 (MAX_VALUE + 1 == MIN_VALUE)")
  void wrapsOnOverflow() {
    fail("TODO(Q02) 직접 작성");
  }
}
