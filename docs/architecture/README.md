# 아키텍처 그림

원본은 [archify](https://github.com/tt-a1i/archify) 명세인 `*.json` 이고, README · docs 는 같은 이름의 `*.svg` 를 씁니다. SVG 는 GitHub 의 라이트 · 다크 테마를 따라갑니다. archify 카드는 SVG 에 들어가지 않으므로 그림의 설명은 각 docs 문서에 둡니다.

## 갱신

1. `*.json` 을 고칩니다.
2. archify 로 검증하고 HTML 을 만듭니다.
   ```bash
   node bin/archify.mjs deliver <type> <name>.json <name>.html --quality showcase
   ```
3. HTML 을 브라우저로 열고 **Export → SVG** 로 받은 파일로 `<name>.svg` 를 바꿉니다.

HTML 과 화면 검사 결과물은 커밋하지 않습니다(`.gitignore`).
