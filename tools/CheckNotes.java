import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * notes/ 점검 도구. 실행: make notes  (= java tools/CheckNotes.java notes)
 *
 * <p>오류 (종료 코드 1):
 * <ul>
 *   <li>깨진 링크: [[이름]]에 해당하는 노트가 없음
 *   <li>링크 없음, 고아 노트: zettel에서 나가는 링크가 없거나, 그 zettel을 링크하는 노트가 없음
 *   <li>요약 없음: 코넬 노트의 ## Summary 가 비어 있음
 *   <li>지도 누락: JLS/JVMS/PyRef 코넬 노트인데 장 지도에서 그 절이 체크·링크되지 않음
 * </ul>
 * 마지막에 퀘스트 상태와 스펙별 진행률을 출력한다.
 */
public class CheckNotes {

  static final Pattern LINK = Pattern.compile("\\[\\[([^\\]]+?)]]");
  static final Pattern FENCE = Pattern.compile("(?s)```.*?```");
  static final Pattern INLINE_CODE = Pattern.compile("`[^`\\n]*`");
  static final Pattern COMMENT = Pattern.compile("(?s)<!--.*?-->");
  static final Pattern FRONT = Pattern.compile("(?s)\\A---\\n(.*?)\\n---\\n");

  record Note(Path path, String name, String text, Map<String, String> meta) {
    String type() {
      return meta.getOrDefault("type", "");
    }
  }

  public static void main(String[] args) throws IOException {
    Path root = Path.of(args.length > 0 ? args[0] : "notes");
    List<Note> notes = load(root);
    Map<String, Note> byName = new HashMap<>();
    List<String> errors = new ArrayList<>();
    for (Note n : notes) {
      Note before = byName.put(n.name(), n);
      if (before != null) {
        errors.add("이름 중복   " + rel(root, n) + " ↔ " + rel(root, before));
      }
    }

    Map<String, Set<String>> inbound = new HashMap<>();
    for (Note n : notes) {
      for (String target : links(n.text())) {
        if (!byName.containsKey(target)) {
          errors.add("깨진 링크   " + rel(root, n) + " → [[" + target + "]]");
        } else if (!target.equals(n.name())) {
          inbound.computeIfAbsent(target, k -> new HashSet<>()).add(n.name());
        }
      }
    }

    for (Note n : notes) {
      switch (n.type()) {
        case "zettel" -> {
          if (links(n.text()).stream().allMatch(t -> t.equals(n.name()))) {
            errors.add("링크 없음   " + rel(root, n) + " (나가는 링크가 하나도 없음)");
          }
          if (inbound.getOrDefault(n.name(), Set.of()).isEmpty()) {
            errors.add("고아 노트   " + rel(root, n) + " (이 노트를 링크하는 노트가 없음)");
          }
        }
        case "cornell" -> {
          if (section(n.text(), "Summary").isBlank()) {
            errors.add("요약 없음   " + rel(root, n) + " (## Summary 가 비어 있음)");
          }
          String spec = n.meta().getOrDefault("spec", "").toLowerCase();
          String sec = n.meta().getOrDefault("section", "").replace("\"", "");
          if (sec.matches("\\d+(\\.\\d+)*")) {
            String map = "%s-ch%02d".formatted(spec, Integer.parseInt(sec.split("\\.")[0]));
            Note chapter = byName.get(map);
            if (chapter != null) {
              boolean listed = chapter.text().lines()
                  .anyMatch(l -> l.startsWith("- [x]") && l.contains("[[" + n.name() + "]]"));
              if (!listed) {
                errors.add("지도 누락   " + rel(root, n) + " ([[" + map + "]]에서 §" + sec
                    + " 줄을 '- [x] §" + sec + " … → [[" + n.name() + "]]'로 바꾸세요)");
              }
            }
          }
        }
        default -> {}
      }
    }

    printQuests(notes);
    printProgress(notes);

    Map<String, Integer> counts = new TreeMap<>();
    for (Note n : notes) counts.merge(n.type().isEmpty() ? "(type 없음)" : n.type(), 1, Integer::sum);
    System.out.println();
    System.out.println("노트 " + notes.size() + "개 " + counts);
    if (errors.isEmpty()) {
      System.out.println("점검 통과: 문제 없음");
    } else {
      System.out.println("문제 " + errors.size() + "건:");
      errors.forEach(e -> System.out.println("  " + e));
      System.exit(1);
    }
  }

  static void printQuests(List<Note> notes) {
    Map<String, List<String>> byStatus = new TreeMap<>();
    notes.stream()
        .filter(n -> n.type().equals("quest"))
        .sorted((a, b) -> a.name().compareTo(b.name()))
        .forEach(n -> byStatus.computeIfAbsent(n.meta().getOrDefault("status", "?"), k -> new ArrayList<>())
            .add(n.meta().getOrDefault("id", n.name())));
    System.out.println("퀘스트");
    for (String s : List.of("doing", "todo", "done", "planned")) {
      if (byStatus.containsKey(s)) System.out.printf("  %-8s %s%n", s, String.join(" ", byStatus.get(s)));
    }
  }

  static void printProgress(List<Note> notes) {
    Map<String, int[]> total = new TreeMap<>();
    Map<String, List<String>> started = new TreeMap<>();
    for (Note n : notes) {
      if (!n.type().equals("map") || !n.meta().containsKey("chapter")) continue;
      String spec = n.meta().get("spec");
      long done = n.text().lines().filter(l -> l.startsWith("- [x]")).count();
      long all = done + n.text().lines().filter(l -> l.startsWith("- [ ]")).count();
      int[] t = total.computeIfAbsent(spec, k -> new int[2]);
      t[0] += (int) done;
      t[1] += (int) all;
      if (done > 0) {
        started.computeIfAbsent(spec, k -> new ArrayList<>())
            .add("%s장 %d/%d".formatted(n.meta().get("chapter"), done, all));
      }
    }
    System.out.println("스펙 진행률 (내 코넬 노트가 있는 절 / 전체 절)");
    total.forEach((spec, t) -> System.out.printf("  %-6s %3d / %3d  %s%n",
        spec, t[0], t[1], String.join(", ", started.getOrDefault(spec, List.of()))));
  }

  static List<Note> load(Path root) throws IOException {
    List<Note> out = new ArrayList<>();
    try (Stream<Path> s = Files.walk(root)) {
      for (Path p : s.filter(p -> p.toString().endsWith(".md")).sorted().toList()) {
        String r = root.relativize(p).toString();
        if (r.startsWith("_templates") || r.startsWith(".obsidian") || r.startsWith(".trash")) continue;
        String text = Files.readString(p);
        String name = p.getFileName().toString().replaceFirst("\\.md$", "");
        out.add(new Note(p, name, text, frontMatter(text)));
      }
    }
    return out;
  }

  static Map<String, String> frontMatter(String text) {
    Map<String, String> meta = new HashMap<>();
    Matcher m = FRONT.matcher(text);
    if (m.find()) {
      for (String line : m.group(1).split("\n")) {
        int i = line.indexOf(':');
        if (i > 0 && !line.startsWith(" ")) {
          meta.put(line.substring(0, i).trim(), line.substring(i + 1).replaceFirst("\\s+#.*$", "").trim());
        }
      }
    }
    return meta;
  }

  /** 코드 블록, 인라인 코드, HTML 주석 속 [[...]]는 링크로 보지 않는다. */
  static List<String> links(String text) {
    String body = COMMENT.matcher(text).replaceAll("");
    body = FENCE.matcher(body).replaceAll("");
    body = INLINE_CODE.matcher(body).replaceAll("");
    List<String> out = new ArrayList<>();
    Matcher m = LINK.matcher(body);
    while (m.find()) {
      String t = m.group(1).split("\\\\?\\|", 2)[0].split("#", 2)[0].trim();
      if (!t.isEmpty()) out.add(t);
    }
    return out;
  }

  static String section(String text, String heading) {
    String body = COMMENT.matcher(text).replaceAll("");
    Matcher m = Pattern.compile("(?ms)^## " + Pattern.quote(heading) + "\\s*$(.*?)(?=^## |\\z)").matcher(body);
    return m.find() ? m.group(1).trim() : "";
  }

  static String rel(Path root, Note n) {
    return root.relativize(n.path()).toString();
  }
}
