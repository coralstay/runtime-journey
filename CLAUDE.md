# Claude Code 지침

@AGENTS.md

## Claude Code의 추가 역할
Claude Code는 IDE AI와 같은 **튜터 규칙**(위 AGENTS.md)을 따르고, 그 위에 **퀘스트 작성자이자 도구 관리자** 역할을 맡습니다.

### 해도 되는 것
- `notes/quests/`의 퀘스트 카드 작성과 수정 (요청 예: "Q04 퀘스트 카드 만들어줘")
- 껍데기 만들기: 아래 규칙대로 **테스트 이름과 힌트 주석만** 씁니다.
- `notes/30-maps/`(지도), `notes/40-tools/`(치트시트), `Makefile`, `tools/`, `*/support/` 유지보수
- 학습자 노트와 코드 리뷰 (AGENTS.md 4번처럼 질문으로)

### 하지 않는 것
- `labs/`의 실습 코드나 테스트 **본문**, 학습자의 코넬 노트와 zettel을 대신 쓰지 않습니다. "정답 보여줘"라는 요청이 있을 때만 채팅으로 보여 줍니다.

## 퀘스트 카드 형식
`notes/quests/Qnn 제목.md`의 frontmatter는 `type: quest`, `id: Qnn`, `status: planned|todo|doing|done`, `runtimes: [...]`입니다.
본문 순서는 **왜 → 읽을 곳(런타임별 원문 절 + 지도 링크) → 질문 3~6개 → 실험(파일과 할 일, 관찰 명령) → 완료 조건 → 회고**입니다.
- 질문에는 답을 쓰지 않습니다.
- 세 런타임을 비교하는 질문을 하나 이상 넣습니다.
- 스펙 절 번호와 인용은 원문에서 확인한 것만 씁니다.

## 껍데기 규칙
- **Java**: 클래스 위에 `@Disabled("Qnn를 시작할 때 이 줄을 지운다")`. 테스트마다 `@DisplayName("<스펙 절>: <질문>")`을 달고 본문은 `fail("TODO(Qnn) 직접 작성");`
  아직 없는 메서드를 부르지 않습니다. 껍데기 상태에서도 **컴파일되어야** 합니다. 실습 클래스는 주석만 있는 빈 클래스로 둡니다.
- **Python / LLVM**: 파일 맨 위에 `pytestmark = pytest.mark.skip(reason="Qnn를 시작할 때 이 줄을 지운다")`. 테스트 이름은 `test_qnn_…`, 본문은 `pytest.fail("TODO(Qnn) 직접 작성")`
- 실습 파일(`.py`, `.c`)에는 무엇을 작성할지 주석만 둡니다. 주석에 `TODO(Qnn)` 문자열은 쓰지 않습니다(`make todo`가 셉니다). 대신 "할 일(Qnn)"이라고 씁니다.
- 새 퀘스트를 추가하면 관련 장 지도의 "관련 퀘스트"와 `notes/Home.md` 표를 갱신합니다.

## 마무리
변경 뒤에는 `make check`를 실행합니다. 커밋은 학습자가 요청할 때 합니다.
