# AXIS 35 — Phase 1

MagicX ONE35向けのWonderSwan / WonderSwan Colorライブラリです。Android 9以上に `io.github.athumb24.axis35` としてインストールされ、既存フロントエンドと共存できます。

## ライブラリ

- 初回起動時にWS・WSCフォルダ、または両方を含む親フォルダを選びます。下位フォルダの `.ws`、`.wsc` と、対応ROMを含む `.zip` を表示します。ZIP内の対応ROMが複数ある場合、ライブラリ上では1本として表示します。
- ROM名に対応する既存のMIX V2画像を、ROMと同じフォルダおよび `image` / `images` などの下位フォルダから探します。画像が別の場所にある場合は設定から追加フォルダを選べます。追加フォルダを読み取れないときはROMフォルダ内の画像を表示します。
- 横画面ではゲーム一覧と画像を並べ、縦画面では上下に配置します。「設定 → 画面の向き」から自動回転・横・縦・縦（反転）を選べます。向きフィルターは「すべて」「横向き」「縦向き」「未分類」を切り替えます。ゲーム実行中の画面向きはRetroArch側の設定に従います。
- 横持ちでは方向キーで選択、Aで決定・起動、Bで設定ボタンへ移動、Xで向きフィルターを切り替え、YまたはStartで設定を開きます。実機のボタン割り当ては端末のAndroidキーマッピングに依存します。

縦持ちの初期設定ではABXYが下側になる向きで十字キーを回転し、Xで決定、Yで戻る（一覧では設定に移動）、Aで絞り込み、BまたはStartで設定を開きます。「設定 → 縦持ちのボタン配置」で逆向きや変換なしも選べます。対象はAXIS 35の一覧とダイアログです。「設定 → 起動情報」で選択中のROM名と起動先を確認できます。

「設定 → ボタン確認」では、Androidから届いたキーとAXIS 35で変換したキーを対比できます。StartまたはAndroidの戻るで終了します。OSが処理するホームボタンなど、アプリに届かない操作は表示されません。画面を縦横に切り替えるときは読み込み済みの一覧を再利用します。SDカードの内容を更新したら「設定 → 再スキャン」を選んでください。

一覧の設定はアプリ専用領域内です。Androidのフォルダ選択画面から読み取り権限だけを保持し、選択済みフォルダ内のファイルを参照します。

## RetroArchで起動

RetroArchに **Beetle Cygne (WonderSwan/Color)** コアを用意してください。設定から対象インストールを選べます。自動選択の優先順は `com.retroarch.aarch64`、`com.retroarch`、`com.retroarch.ra32` です。Dawnと同じRetroArchを選んだ場合、ゲーム実行時はそのRetroArch自身が現在の設定、セーブディレクトリ、履歴を使用します。初回試験には未プレイのテスト用ROMか、既に別に設定済みのRetroArchを使ってください。

- **読み取りURI** は対応版向けです。Androidのフォルダ選択画面で許可したROMを、対応するRetroArchへ1ファイル単位の読み取り権限で渡します。外部インテントでのURI受け取りには、[上流変更 2068dafb](https://github.com/libretro/RetroArch/commit/2068dafb9e) を含むビルドが必要です。
- **ファイルパス** が初期値です。Android標準の外部ストレージから選んだROMで、RetroArch自身にもその場所の読み取り権限がある場合に使えます。古いAndroidで移動可能ストレージの実パスが取得できない場合や、外部ストレージ以外のプロバイダーの場合は、「RetroArchのメニューを開く」から手動で選びます。
- AXIS 35からの引き渡し後のコア起動・動作は、RetroArch画面で確認してください。ZIPの解凍やエミュレーションはRetroArchが担当します。

## ONE35のゲーム用設定（実験版）

「設定 → ゲーム用設定 → ボタンを登録して新規作成」を選び、ABXYを下側にして、下側の十字キー、X、A、Start、Select、ホームを画面の指示順に押します。ホームでAndroidに戻った場合はアプリに戻り「ホームを省略」を選びます。最後に内蔵ストレージの Documents を選択します。

この操作だけは、選択したDocumentsに新規の AXIS35-xxxxxxxx フォルダを作成します。専用のCFG・OPTと空のsaves・statesを作り、RetroArchのCONFIGFILE引数に渡します。登録をやり直すたびに新しい保存先になります。既存セーブは移行しません。RetroArch側にもDocumentsの読み書き権限が必要です。外部アプリが実際に指定を反映するかは実機で確認してください。

v0.1.4から更新した場合は「設定 → ゲーム用設定」で指定された旧AXIS35フォルダを選びます。旧設定のキーとセーブ先を使い、別のサブフォルダに表示設定を作成します。専用設定では英語のRGUIを使い、縦ゲームのSELECT回転を無効にします。

縦タイトルは最初に90°を試します。逆の場合は「ゲーム用設定 → 縦ゲーム 270°」で切り替えます。横・未分類は回転なしで起動します。ホームには登録したキー（省略時はBUTTON_MODE）を割り当て、Start＋Selectもメニュー切り替えに指定します。Androidがシステム用に処理するホームキーはRetroArchに届きません。「専用設定を使わず起動」で従来の起動方法に戻せます。

## デバッグビルド

リポジトリのルートで、JDK 17、Android SDK Platform 35、Build-Tools 36.0.0を用意して実行します。

```sh
./gradlew --no-daemon -p axis35-android testDebugUnitTest lintDebug assembleDebug
```

APKは `axis35-android/build/outputs/apk/debug/axis35-debug.apk` に生成されます。GitHub Actionsでは `axis35/phase1-foundation` へのpushで **AXIS 35 Debug** が実行されます。実行ページの **Artifacts → AXIS35-debug** にAPKを7日間保存します。[Actions一覧](https://github.com/athumb24/axis35/actions?query=branch%3Aaxis35%2Fphase1-foundation)

ローカルビルドとCIビルドではデバッグ署名が異なる場合があります。インストールを切り替える際にAndroidが更新を拒否した場合は、AXIS 35の再インストールとフォルダの再選択が必要です。

## ソースとライセンス

AXIS 35のコードはKaripapのフォークとしてGPL-3.0で提供します。Karipap（syach1）とCannoli（CannoliHQ）にクレジットします。外部RetroArch連携ではKaripapのAndroidアクティビティ・インテント引数とコア指定を参考にしています。既存プロジェクトのライセンスとクレジットはルートにあります。デバッグAPKの実行時依存はAndroid SDKのみで、JUnit 4（EPL-1.0）とHamcrest Core（BSD-3-Clause）はテスト実行時のみ使用します。[GPL-3.0](../LICENSE) · [クレジット](../credits.json) · [依存ライセンス](../licenses)

画面向きの初期データはONE35 Enhanced v0.2.4の `titles.json`（Git blob `0dfbafa45e2d980da683d01a1afd76ea046d2748`）に基づき、200件の識別名と向き（横171、縦29）を使用しています。[ONE35 Enhanced v0.2.4の元データ](https://github.com/athumb24/one35-enhanced/blob/3bc96ba9c8b993dd5d1ade4c86f52be6b3c16c80/titles.json)
