package journey.q03;

import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Q03 테스트 껍데기 (JLS §15.7). 시작할 때 @Disabled 줄을 지운다. 본문은 직접 작성한다.
 * 도구: journey.support.Trace (순서 기록), journey.support.Bytecode (명령 목록)
 */
@Disabled("Q03을 시작할 때 이 줄을 지운다")
class EvaluationOrderTest {

  @Test
  @DisplayName("JLS 15.7.1: i = 2 일 때 (i = 3) * i 의 결과는?")
  void leftOperandFirst() {
    fail("TODO(Q03) 직접 작성");
  }

  @Test
  @DisplayName("JLS 15.7.1: a = 9 일 때 a += (a = 3) 의 결과는? 왼쪽 값은 언제 저장되나")
  void compoundAssignmentSavesLeft() {
    fail("TODO(Q03) 직접 작성");
  }

  @Test
  @DisplayName("JLS 15.7.1: 왼쪽 피연산자가 예외로 끝나면 오른쪽은 평가되나?")
  void leftAbruptSkipsRight() {
    fail("TODO(Q03) 직접 작성");
  }

  @Test
  @DisplayName("JLS 15.7.2: 1 / (0 * boom()) 에서 먼저 나는 예외는?")
  void operandsBeforeOperation() {
    fail("TODO(Q03) 직접 작성");
  }

  @Test
  @DisplayName("JLS 15.7.3: a() + b() * c() 의 호출 순서는? 우선순위는 무엇을 정하나")
  void precedenceIsNotOrder() {
    fail("TODO(Q03) 직접 작성");
  }

  @Test
  @DisplayName("JLS 15.7.4: 인자 목록 f(a(), b(), c()) 의 평가 순서")
  void argumentsLeftToRight() {
    fail("TODO(Q03) 직접 작성");
  }

  @Test
  @DisplayName("JLS 15.26.1: arr()[i()] = f() 의 평가 순서 (Python 과 비교할 것)")
  void arrayAssignmentOrder() {
    fail("TODO(Q03) 직접 작성");
  }
}
