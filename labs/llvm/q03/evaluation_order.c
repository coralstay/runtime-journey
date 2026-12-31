/*
 * Q03 평가 순서: C / LLVM 편 (C 표준 N3220 §6.5).
 *
 * Java 와 Python 은 순서를 "정의"했다. C 는 어떨까?
 *
 * 할 일(Q03): 아래를 직접 작성한다.
 *   - int f(void), int g(void) 를 선언만 하고 (정의 없이)
 *   - int plus(void)   { return f() + g(); }      // 순서가 정해져 있나?
 *   - int both(void)   { return f() && g(); }     // && 는?
 *   - int twice(int i) { i = i++ + 1; return i; } // 이건?
 * 작성한 뒤: make ir F=labs/llvm/q03/evaluation_order.c
 */
