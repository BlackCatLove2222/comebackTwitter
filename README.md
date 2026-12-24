# comebackTwitter

X（旧 Twitter）12.41 を、2020 年頃の Twitter の感覚で使うための改造セット。Piko NewX（crimera/piko-newx v3.75.0）向けのパッチ・翻訳・後処理手順をまとめたもの。

> 配布するのは自作のパッチ・翻訳・ソース・文書だけです。**パッチ済み APK や X アプリ本体は含みません。** 本家 APK は各自で用意し、Morphe で自分のコピーにパッチを当ててください。

## ⚠ v8 以前をお使いの方へ

v8 には既知の不具合が 2 つあります（フィルター設定のファイル書き出し／取り込みが動作しない、ドロワーをドラッグで開くとカクつく）。どちらも v9 以降で修正済みです。**最新版 v12 の利用を推奨します。**

## 何が変わるか

詳細は [SPEC.md](SPEC.md)、版ごとの履歴は [CHANGELOG.md](CHANGELOG.md) を参照。

### 見た目と用語

- 設定 UI を完全日本語化（リソース文字列 486 件すべて＋ハードコードされた文字列 135 種）
- ポスト→ツイート、リポスト→リツイートなど、用語を Twitter 時代に
- アプリ名は「Twitter」、ヘッダーに青い鳥が戻る
- 初期設定も 2020 年基準（共有リンクのドメインは twitter.com、表示回数は非表示 など）
- テーマはライト／ダークブルー（Dim、#15202B）／ブラック（純黒 #000）。Piko 設定の「外観」で一括切替
- 引っ張って更新の音（開始「プスッ」／完了「ポン」）と旧 Material 風スピナーを再現 ※音源は各自で抽出して埋め込む方式（配布しません）
- 送信完了は往年の水色バナーに。タップで送信したツイートが開く
- DM アイコンは封筒マークに復帰

### 消えるもの

- ホームの「追加」タイル、プロフィールヘッダーの Grok・検索アイコン、自分プロフィールの「共有」ボタン
- 「Made on X」「Grok で作成」ラベル ※写真のユーザータグ付けは残しています（別物です）
- 通知許可のお願いシート、起動時の OS 許可ダイアログ、満足度調査ポップアップ、コンポーザーのブースト勧誘
- Explore の「本日のニュース」・トレンド・広告バナー（検索そのものは残ります）

### フィルター（このセットの中心）

- **ゾンビフィルター**: 外国語文字種、絵文字のみ、重複・近似重複、本文コピー＋リンク、連投などのスパム返信を理由コード付きで非表示。ルール別にオン／オフでき、隠した返信は理由つきで見直せます
- **指定アカウント非表示**: 数値 ID で指定したアカウントを、スレッド・タイムライン・プロフィール・検索候補からクライアント側だけで非表示（サーバーには触れず、ブロックもしません）。同梱の対象リストは空なので、自分のビルドで ID を入れて使います
- **カテゴリ別ミュート**: ニュース／政治／荒らし／晒し／炎上／ジェンダー／水商売／日韓・日中対立／宗教・移民／地域・原発／誘導・釣り の全 11 カテゴリ＋カスタム。本文・引用文に加えてリンク先 URL も照合し、どのカテゴリのどの語で隠したかを記録します
- **おすすめキープフィルター**: フォロー外のおすすめ投稿を、技術系／動物に合うものだけ残します。フォロー判定の材料が取れていないページは丸ごと通す安全設計で、材料はアカウントごとに分離されます
- **自分関連は免除**: 自分の投稿、自分宛ての返信・メンション、自分の投稿の引用は、どのフィルターでも隠しません
- **ミュートワードは表示名も照合**: キーワードルールの「ユーザー名」照合は @ハンドルだけでなく表示名も見ます。リツイート・引用では元の作者／引用元の作者も対象で、絵文字の異体字セレクタの有無も吸収します
- フィルター設定は JSON で書き出し／取り込み可能（ファイル／クリップボード、置き換えとマージが選べます）。指定アカウント ID は書き出しに含めません

### ダウンロードと保存メディア

- 同名ファイルがある場合はダウンロード前に「上書き／別名で保存／キャンセル」を確認（トグルで無効化でき、無効時は自動で別名保存）。完了表示はアプリ内通知だけに一本化
- 保存先の初期値は画像 Pictures/Twitter、動画 Movies/Twitter
- 保存したメディアはアプリ内ビューアで表示。開くたびに指紋／画面ロック認証が必須で、画像／動画／GIF のタブ（件数つき）で振り分け、長押しで削除もできます。`.nomedia` のあるフォルダの中身も SAF 経由でアプリ内だけ見られます（メディアスキャンは誘発しないので、ギャラリーに出ない状態は維持されます）

### その他

- スレッドの返信の並び順を「関連性」に固定し、著者の自己スレッドが連結して並ぶように
- 詳細ヘッダーの行は「N 件の引用を表示」ピボットにし、返信数にかかわらず常時表示
- 「返信先: @〜さん」行が復活（サーバーが返信リンクデータを返す画面だけ。通知タブでは表示、ツイート詳細のスレッドでは現行のサーバー応答にデータが無いため出ません）
- フォロー中タブの並び順は常に「最新」
- プロフィールタブは ツイート／返信／メディア／いいね の 4 つだけ
- ドロワーをドラッグで開くときの引っかかりを修正
- **GIFアバター**: 自分のアバター表示を、端末で選んだ GIF に差し替えられます（自分の画面だけ。アカウントごとに設定可能）

### できなかったこと（正直な記録）

- 投稿元ラベル（「Twitter for Android」等）は復活できません。現行 X の GraphQL は `source` フィールド自体を要求しておらず、クライアントにデータが届きません
- 他人のいいね一覧もサーバー側の仕様で非公開です

## 必要なもの

| もの | 備考 |
|---|---|
| X 12.41.0-prod.01 の APK（APKM 形式） | **各自で用意してください**（本リポジトリには含まれません）。バージョンが違うとパッチが当たりません |
| Morphe パッチャー | Morphe Manager、または Morphe CLI（morphe-desktop）。https://morphe.software |
| （任意）JDK / Android build-tools | 後処理（[BUILD.md](BUILD.md) の手順 B）を行う場合に必要です |

## 適用手順の概略

1. Morphe で `patches/patches-3.75.0-jp.mpp` をパッチソースとして読み込み、`patches/options-jp.json` の設定（Clone 有効＝パッケージ名 `com.twitter.android.piko`、Restore Twitter branding 有効）で、自分の X 12.41.0-prod.01 にパッチを当てる（49 パッチ適用）
2. 完全な仕様にするには、[BUILD.md](BUILD.md) の「手順 B: 後処理」も実施する
3. 自分の署名鍵で署名してインストールする（**署名鍵は全バージョンで同じものを使い続けてください**。鍵が違うと上書き更新できません）

詳しい手順は [BUILD.md](BUILD.md)、維持すべき仕様の一覧は [SPEC.md](SPEC.md) を参照してください。

## 注意

- 本プロジェクトは非公式のファンメイド改造であり、**X Corp. とは一切関係ありません**。「Twitter」「X」等の名称・ロゴは各権利者の商標です
- 本リポジトリはパッチ済み APK・アプリ本体・音源ファイル・署名鍵を配布しません。パッチの適用は各自の責任で行ってください
- X 本体のアップデートやサーバー側の仕様変更により、予告なく動作しなくなることがあります
- アカウントへの影響等について作者は責任を負いません。心配な場合はサブアカウント等で試してください

## クレジット

- 作者: **ネコセンパイ**（[BlackCatLove2222](https://github.com/BlackCatLove2222)）
- 共作: **ミスティ**
- 上流プロジェクト: [crimera/piko-newx](https://github.com/crimera/piko-newx)（パッチ本体。ライセンス条件は上流リポジトリを確認してください）、[Morphe](https://morphe.software)（パッチャー基盤。ReVanced の系譜）

アプリ内の Piko バージョン表示には「Piko %s · ミスティ」のクレジットが入ります。

---

## English summary

**comebackTwitter** is a Japanese customization set for [Piko NewX](https://github.com/crimera/piko-newx) on X 12.41.0-prod.01 that brings the client close to the circa-2020 Twitter experience: full Japanese localization of the patch UI, Twitter-era terminology （ツイート / リツイート）, 2020-baseline defaults, a pure-black theme next to Dim, the classic pull-to-refresh sounds and spinner, the envelope DM icon, and removal of modern clutter (the home "add tab" tile, header Grok/search icons, the own-profile Share button, the "Made on X" / "Created with Grok" labels — photo user-tags are kept). It also pins thread reply sorting to Relevance, turns the detail header into a quote-count pivot, restores the "Replying to @…" row where the server supplies the data, and adds a filter suite: a zombie-reply filter with per-rule toggles and a review list, client-side hiding of designated accounts by numeric ID, category-based muting across eleven presets (link URLs matched too), and a keep-filter that narrows recommendations to tech and animals. Downloads ask before overwriting, and saved media can be browsed in an authenticated in-app viewer, including files in `.nomedia` folders via SAF.

This repository distributes **only our own work** — the modified patch bundle, translations, helper source code, and documentation. It does **not** contain any patched APK, any part of the X app, sound files, or signing keys. Obtain your own copy of X 12.41.0-prod.01 and patch it yourself with [Morphe](https://morphe.software). See [BUILD.md](BUILD.md) for the full procedure and [SPEC.md](SPEC.md) for the maintained specification. Unofficial fan work; not affiliated with X Corp. Author: ネコセンパイ (BlackCatLove2222), co-author: ミスティ. Based on crimera/piko-newx; refer to the upstream repository for its terms.
