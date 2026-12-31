---
type: quest
id: Q00
status: todo        # todo → doing → done
runtimes: [jvm, cpython, llvm]
---
# Q00 준비와 IDE

> [[Home]] · 다음 [[Q01 빌드 도구 Make Gradle uv]]

## 왜
도구가 제대로 서 있어야 이후 퀘스트에서 "스펙"에만 집중할 수 있습니다. 그리고 IDE 안의 AI가 **튜터처럼** 행동하는지 확인합니다.

## 할 일
1. **IntelliJ IDEA**로 저장소 루트 `runtime-journey/`를 엽니다. Gradle 프로젝트로 자동으로 가져옵니다.
2. IntelliJ 플러그인에서 **Python**을 설치하고 다시 시작합니다. Project Structure → SDK에서 `.venv/bin/python`(3.14)을 고릅니다.
   `labs/cpython` 폴더를 우클릭 → **Mark Directory as → Sources Root**로 지정합니다. 그래야 `from q02.add import add`가 IDE에서도 풀립니다.
3. 터미널(IntelliJ 안 터미널)에서 실행합니다.
   ```bash
   make setup     # uv sync + Gradle 내려받기
   make doctor    # JDK 25, Gradle, uv, Python 3.14, LLVM, make, cmake 버전
   make check     # 테스트는 전부 "건너뜀"(skipped), 노트 점검 통과
   make todo      # 퀘스트별 남은 TODO 개수
   ```
4. **Obsidian**에서 `runtime-journey/notes/`를 보관함으로 엽니다. 시작 페이지는 [[Home]]입니다.
5. **AI 튜터 확인**: IntelliJ AI 채팅에 "이 프로젝트에서 너의 역할과 규칙을 말해 줘"라고 물어봅니다. `AGENTS.md`의 규칙(정답 대신 힌트, 스펙 절 근거)을 말하면 성공입니다.
6. [[tool-jvm]]에서 `java -XshowSettings:all -version`을 실행해 보고, 눈에 띈 것 하나를 `00-inbox`에 적습니다.

## 완료 조건
- [ ] `make doctor`가 모든 버전을 출력한다
- [ ] `make check`가 통과한다 (건너뛴 테스트만 있음)
- [ ] IDE AI가 튜터 규칙을 말한다
- [ ] `00-inbox`에 첫 메모 하나

## 회고
<!-- 무엇이 막혔나, 무엇을 알게 됐나 -->
