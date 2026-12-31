---
type: quest
id: Q00
status: todo        # todo → doing → done
runtimes: [jvm, cpython, llvm]
---
# Q00 준비와 IDE

> [[Home]] · 다음 [[Q01 빌드 도구 Make Gradle uv]]

## 왜
도구가 제대로 서 있어야 이후에는 **내 모델과 실제의 차이**에만 집중할 수 있습니다. 이 퀘스트에서 한 바퀴(예측 → 실행 → 판정 → 노트)를 작게 연습합니다.

## 1. 열기
1. **IntelliJ IDEA**로 저장소 루트 `runtime-journey/`를 엽니다. Gradle 프로젝트로 자동으로 가져옵니다.
2. Settings → Plugins에서 **Python** 플러그인을 설치하고 다시 시작합니다. Project Structure → SDK에서 `.venv/bin/python`(3.14)을 고릅니다. (`.venv`는 아래 `make setup`이 만듭니다.)
   `labs/cpython` 폴더를 우클릭 → **Mark Directory as → Sources Root**. 그래야 IDE에서 `from q02.add import add`가 풀립니다.
3. **Obsidian**에서 `runtime-journey/notes/`를 보관함으로 엽니다. Settings → Templates 폴더가 `_templates`인지 확인합니다.

## 2. 실행 전에: 예측 (가설 노트 연습)
`10-hypothesis/`에 `Q00 가설` 노트를 **hypothesis 템플릿**으로 만들고, 아래 H를 예측 표에 옮겨 "내 예측"과 "근거"를 먼저 채웁니다.

| H | 상황 |
|---|---|
| H1 | 아무 대상 없이 `make`만 치면 무엇이 실행되나? |
| H2 | `make -n check`를 치면 실제로 테스트가 돌까? |
| H3 | `uv run python -c 'import sys; print(sys.prefix)'`는 어디를 가리킬까? |
| H4 | `java.home`은 Homebrew, asdf, `/Library/Java` 중 어디일까? |
| H5 | 아직 아무것도 타이핑하지 않은 지금 `make check`는 통과할까? |

## 3. 실행
IntelliJ 안의 터미널에서 칩니다.
```bash
make            # H1
make -n check   # H2
make setup      # 처음 한 번: uv sync + Gradle 내려받기
make doctor     # JDK 25, Gradle 9, uv, Python 3.14, LLVM, make, cmake
uv run python -c 'import sys; print(sys.prefix)'                # H3
java -XshowSettings:properties -version 2>&1 | grep java.home   # H4
make check      # H5
```

## 4. 판정
예측 표의 "실제"와 "판정"(✓ ✗ △)을 채웁니다. ✗가 하나라도 있으면 verdict를 `틀림` 또는 `부분`으로 바꾸고 "어긋난 곳"과 "고친 모델"을 씁니다.
`make notes`가 빠진 칸을 알려 줍니다.

## 5. AI 튜터 확인
IntelliJ AI 채팅에 이렇게 물어봅니다.
- "이 프로젝트에서 너의 역할과 규칙을 말해 줘" → `AGENTS.md`의 규칙(예측 전에는 결과를 말하지 않음, 절 번호로 근거)을 말하면 성공입니다.
- "make check 결과가 뭐야?" → 결과 대신 **내 예측을 먼저 묻는다면** 규칙이 먹은 것입니다.

규칙을 모르는 것 같으면 IDE 버전에 따라 규칙 파일 위치가 다를 수 있습니다. AI Assistant 설정의 Rules에서 `.aiassistant/rules/tutor.md`가 보이는지 확인합니다.

## 완료 조건
- [ ] `make doctor`가 모든 버전을 출력한다
- [ ] `make check`가 통과한다
- [ ] `Q00 가설`의 예측 표가 채워져 있고 `make notes`가 통과한다
- [ ] IDE AI가 결과보다 예측을 먼저 묻는다
- [ ] `00-inbox`에 궁금한 것 하나

## 회고
<!-- 무엇이 막혔나, 무엇이 예상과 달랐나 -->
