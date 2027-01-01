---
type: quest
id: Q00
status: todo        # todo → doing → done
runtimes: [jvm, cpython, llvm]
---
# Q00 준비와 IDE

> [[00-START-HERE|Home]] · 다음 [[Q01-build-tools-make-gradle-uv|Q01 빌드 도구 Make Gradle uv]]

카드의 `Q00`·`H1` 표기나 코드 블록을 읽기 어렵다면 [[reading-first-experiment-cards|처음 실험 카드의 표기와 코드 읽기]]를 먼저 참고합니다.

## 왜
도구가 제대로 준비되어야 이후에는 **내 모델과 실제의 차이**에 집중할 수 있습니다. 이 준비 카드에서는 예측 → 실행 → 판정 → 학습 기록의 한 바퀴를 작게 연습합니다.

## 1. 열기
1. **IntelliJ IDEA**에서 실습용 비공개 작업 복사본의 루트 `runtime-journey/`를 엽니다. 공개 저장소는 교안·도구의 기준본으로 남겨 두고, 예측을 입력하거나 개인 자료를 추가하지 않습니다. Gradle 프로젝트로 자동으로 가져옵니다.
2. Python 코드를 IntelliJ에서 편집하려면 Settings → Plugins에서 **Python** 플러그인을 설치하고 다시 시작합니다. Project Structure → SDK에서 `.venv/bin/python`(3.14)을 고르되, 아래 환경 준비를 마쳐 `.venv`가 실제로 생긴 다음 선택합니다. 아직 없으면 선택을 미루세요.
   `labs/cpython` 폴더를 우클릭 → **Mark Directory as → Sources Root**. 그래야 IDE에서 `from q02.add import add`가 풀립니다.
3. Vim 방식으로 편집하고 싶다면 IntelliJ 플러그인 **IdeaVim**을 사용합니다. 설치·활성화 상태는 Settings/Preferences → Plugins에서 확인합니다. 별도 Neovim을 실행할 필요는 없습니다.
4. IdeaVim을 작업 중 계속 참고할 수 있도록 Project 도구 창에서 `notes/50-tools/tool-ideavim.md`를 우클릭하고 **Open in Right Split**을 선택합니다 (`Shift+Enter`도 가능). 오른쪽에 열린 탭을 우클릭해 **Pin Tab**을 고정하고, 퀘스트 카드나 코드는 왼쪽 편집기에서 엽니다. Normal mode의 `<C-w>h`/`<C-w>l`로 좌우 분할 사이를 이동합니다. 키 대응표와 충돌 시 대안은 [[tool-ideavim]]에 있습니다.
5. **Obsidian**을 쓴다면 저장소 밖의 개인 비공개 vault를 엽니다. 공개 작업 복사본의 `notes/`를 개인 기록용 vault로 열지 마세요. 템플릿 삽입을 원하면 공개본의 `notes/_templates/`를 개인 vault의 폴더로 복사한 뒤 Obsidian의 Templates 폴더로 지정합니다.

## 2. 질문마다 한 바퀴씩
저장소 밖의 개인 비공개 보관함에 `Q00 가설` 노트를 만듭니다. `notes/_templates/hypothesis.md`는 형식 참고용 템플릿입니다. H1부터 시작해 **현재 질문 하나만** 예측 표에 옮기고 `내 예측`과 `근거`를 씁니다. 그 질문의 명령을 실행한 뒤 `실제`와 `판정`까지 기록하고 나서 다음 H로 넘어갑니다. H1–H5를 미리 전부 예측하거나 명령을 한꺼번에 실행하지 않습니다.

| H | 상황 |
|---|---|
| H1 | 아무 대상 없이 `make`만 치면 무엇이 실행되나? |
| H2 | `make -n check`를 치면 실제로 테스트가 돌까? |
| H3 | `uv run python -c 'import sys; print(sys.prefix)'`는 어디를 가리킬까? |
| H4 | `java.home`은 Homebrew, asdf, `/Library/Java` 중 어디일까? |
| H5 | 아직 아무것도 타이핑하지 않은 지금 `make check`는 통과할까? |

### 더 생각해 볼 질문
- H2의 출력과 실제 생성·변경된 파일을 비교하면 명령 표시와 실행을 어떻게 구분할까? [GNU Make의 “Instead of Executing Recipes”](https://www.gnu.org/software/make/manual/html_node/Instead-of-Execution.html)를 확인하세요.
- H5에서 테스트 수가 0개라면 성공 종료만으로 무엇을 확인할 수 있고 무엇은 확인할 수 없을까? 테스트 수와 종료 상태를 따로 기록해 보세요.
- IDE가 선택한 Python과 터미널의 `uv run` Python이 같다는 것을 어떻게 확인할까? 각각의 `sys.executable`을 비교해 보세요. [uv Projects 문서](https://docs.astral.sh/uv/concepts/projects/)에서 환경 선택도 확인합니다.

저장소 루트(`Makefile`이 있는 폴더)의 터미널에서 아래 순서대로 진행합니다. IntelliJ 내장 터미널을 써도 됩니다. 각 H에서 **예측·근거 → 명령 하나 실행 → 출력 기록·판정**을 끝낸 뒤 다음 H로 갑니다.

### H1 — 기본 명령
**예측:** 인자나 대상을 주지 않고 `make`를 실행하면 무엇을 볼 수 있을까요? 현재 모델과 근거를 기록합니다.

```bash
make
```

**관찰·기록:** 표시된 내용을 필요한 만큼 그대로 적고 예측과 비교해 판정합니다. 끝낸 다음 H2로 이동합니다.

### H2 — `make -n`의 동작
**예측:** `make -n check`는 무엇을 표시할까요? 어떤 동작이 실제로 일어날 수 있다고 생각하는지 근거와 함께 적습니다.

```bash
make -n check
```

**주의:** `-n`은 모든 경우에 안전한 가상 실행을 보장하지 않습니다. GNU Make는 재귀 `$(MAKE)`가 포함된 레시피를 실제로 실행할 수 있으므로, 실행 전에 [GNU Make 설명](https://www.gnu.org/software/make/manual/html_node/Instead-of-Execution.html)과 저장소 `Makefile`의 해당 레시피를 확인하세요. 파일을 바꾸거나 삭제하는 동작이 보이면 중단합니다.

**관찰·기록:** 출력된 명령과 실제 출력·파일 변화 여부를 구분해 적고 판정합니다. 이 H를 마친 뒤에만 환경을 준비합니다.

### 환경 준비 — H2와 H3 사이
처음 준비하거나 필요한 도구가 없는 경우 `make setup`을 실행합니다. 이 명령은 Python 환경을 맞추고 Gradle 작업을 수행하며, 필요한 구성 요소를 다운로드할 수 있습니다. 다운로드나 환경 변경을 원하지 않으면 실행을 멈추고 먼저 확인하세요. 준비 뒤 `make doctor`로 도구 버전을 확인합니다. 출력이나 오류는 별도로 기록하되 H1–H5의 예측·판정과 섞지 않습니다. `.venv`가 만들어졌다면 IntelliJ Python SDK에서 그 인터프리터를 선택할 수 있습니다.

### H3 — `uv`가 고른 Python 환경
**예측:** 이 명령의 `sys.prefix`는 어떤 환경을 가리킬까요? H3만 예측하고 근거를 씁니다.

```bash
uv run python -c 'import sys; print(sys.prefix)'
```

**관찰·기록:** 출력 경로를 그대로 적고 판정한 다음 H4로 이동합니다. 환경 준비 오류가 난다면 예측 실패로 판정하지 말고 먼저 준비 문제를 해결합니다.

### H4 — Java 설치 위치
**예측:** 현재 선택된 Java의 `java.home`은 어디를 가리킬까요? 경로에 대한 예측과 근거를 적습니다.

```bash
java -XshowSettings:properties -version 2>&1 | grep java.home
```

**관찰·기록:** 표시된 `java.home`을 적고 판정합니다. 명령 자체가 실패하면 Java 설치·터미널 환경 문제인지 먼저 구분한 뒤 H5로 넘어갑니다.

### H5 — 아직 실험 코드를 입력하지 않은 상태 점검
**예측:** 현재 상태에서 `make check`는 어떤 종료 상태와 테스트 수를 보일까요? 성공/실패만이 아니라 테스트가 실제 수집되는지도 예측합니다.

```bash
make check
```

**주의:** 이 명령은 테스트·빌드·노트 점검을 실행하고 빌드 산출물이나 캐시를 만들 수 있습니다. Q01의 빌드 도구 테스트는 `labs/build/make/out/`을 지우고 다시 만들 수 있으므로 그 안에 보존할 파일이 있으면 실행하지 마세요. 자세한 주의는 Q01 카드를 확인하고, 저장소 루트에서 실행합니다.

**관찰·기록:** 종료 상태, 테스트 수집 수, 오류 종류와 `make blanks` 결과를 각각 적고 판정합니다. 컴파일·수집 오류, 오타, 경로·환경 문제는 예측이 틀렸다는 증거가 아닙니다. 테스트 수가 0이면 성공 종료만으로 예측이 검증됐다고 할 수 없으므로 그 한계도 기록합니다.

## 3. 학습 기록 마무리
각 H의 예측·실제·판정은 개인 비공개 보관함에 해당 질문이 끝날 때마다 기록합니다. ✗가 있으면 즉시 예측을 고치지 말고 `어긋난 곳`과 원문을 확인한 뒤 `고친 모델`을 적습니다. `make notes`는 현재 작업 복사본의 `notes/`만 검사하고 외부 보관함을 확인하지 않습니다. 이 단계의 `make check`가 성공해도 학습 내용 전체가 검증됐다는 뜻은 아닙니다.

## 4. AI 튜터 확인
IntelliJ AI 채팅에 이렇게 물어봅니다.
- "이 프로젝트에서 너의 역할과 규칙을 말해 줘" → `AGENTS.md`의 규칙(예측 전에는 결과를 말하지 않음, 절 번호로 근거)을 말하면 성공입니다.
- "make check 결과가 뭐야?" → 결과 대신 **내 예측을 먼저 묻는다면** 규칙이 먹은 것입니다.

IdeaVim은 IntelliJ 편집기 안에서 동작하므로 AI 튜터 채팅과 함께 사용할 수 있습니다. 편집기에서 나오는 예상 결과를 먼저 AI에게 묻지 말고, 학습 규칙에 따라 먼저 자기 예측을 적습니다.

규칙을 모르는 것 같으면 IDE 버전에 따라 규칙 파일 위치가 다를 수 있습니다. AI Assistant 설정의 Rules에서 `.aiassistant/rules/tutor.md`가 보이는지 확인합니다. 테스트가 실패했을 때도 즉시 모델 오류로 단정하지 말고, 먼저 컴파일·수집 오류와 파일 경로·환경을 확인합니다.

## 완료 조건
- [ ] `make doctor`가 모든 버전을 출력한다
- [ ] `make check`가 통과한다
- [ ] H1–H5를 각각 예측→실행→기록·판정 순서로 진행했고, 비공개 개인 보관함의 `Q00 가설`에 기록했다
- [ ] `make notes`가 통과한다
- [ ] IDE AI가 결과보다 예측을 먼저 묻는다
- [ ] IdeaVim 안내를 오른쪽 분할에 열고 고정해 작업 파일 옆에서 볼 수 있다 (IdeaVim 사용자)
- [ ] 개인 비공개 보관함의 inbox에 궁금한 것 하나

## 회고
<!-- 무엇이 막혔나, 무엇이 예상과 달랐나 -->
