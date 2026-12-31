package journey.support;

import java.util.ArrayList;
import java.util.List;

/**
 * 도구: 평가 순서 기록기. 식 안에 {@code t.log("이름", 값)}을 끼워 넣으면 평가된 순서대로 이름이 쌓인다.
 *
 * <pre>{@code
 * var t = new Trace();
 * int r = t.logInt("a", 1) + t.logInt("b", 2);
 * t.events();   // [a, b]
 * }</pre>
 */
public final class Trace {
  private final List<String> events = new ArrayList<>();

  public <T> T log(String event, T value) {
    events.add(event);
    return value;
  }

  public int logInt(String event, int value) {
    events.add(event);
    return value;
  }

  /** 기록을 남긴 뒤 예외를 던진다. 식이 "갑자기 끝나는(abrupt completion)" 경우를 만든다. */
  public int fail(String event) throws Exception {
    events.add(event);
    throw new Exception(event);
  }

  public List<String> events() {
    return List.copyOf(events);
  }
}
