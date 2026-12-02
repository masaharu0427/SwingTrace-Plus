# SwingTrace Plus 1.0.1（独立アプリ・試験版）

- パッケージID: `jp.golfswing.swingtrace.plus`。SwingTrace 1.0.26 / GolfAutoCaptureとは別にインストールできます。
- ベース: 添付のSwingTrace 1.0.26、GolfAutoCapture 1.0.5。ヘッド検出モデルと追跡エンジンは元のまま。
- 自動撮影: カメラ権限を許可し、自動撮影開始→アドレス→準備完了→スイング→フィニッシュ検出→保存。最新動画を解析するボタンでトレーサーに戻ります。撮影動画は Movies/SwingTracePlus/Capture に保存されます。
- 解析: 動画選択または自動撮影から受け取るとトリミング画面が表示されます。開始と終了をスライダーで指定し「この範囲で決定」。指定した時間範囲を解析・出力します。元動画は変更しません。トリミングの再設定は解析結果をリセットします。
- 出力先: Movies/SwingTracePlus。描画範囲の旧2択は取り除き、フォローまでを標準にしています。手動終了点は維持。
- 撮影速度30（従来の端末自動設定）/60/120/240fpsを選択できます。対応するカメラ構成のみ使用可能。保存後に平均実測fpsを表示します。解析は従来の最大60fpsの時間グリッドを維持します。
- 動画の長さは元アプリ同様60秒以内。トリミング画面のプレビュー位置はAndroidのデコーダに依存し、コマ単位の厳密な表示は未検証。

## GitHubからAPKを作る
1. 新規リポジトリ `SwingTrace-Plus` を作る。既存リポジトリは変更しない。
2. ZIPを展開し、このREADMEがある階層のファイルとフォルダ一式をアップロード。`.github` と `model_parts` も必須。
3. Actions → Build Android APK → 最新の実行 → Artifacts → SwingTracePlus-APK をダウンロード。
4. ZIPを展開し、app-debug.apkをAndroid端末へ送ってインストール。

AIモデルは18MiB以下の5分割ファイル。GradleのpreBuildで結合しSHA-256を確認します。GitHubのブラウザアップロード上限に収まるようにしています。

## 検証状況
今回も元の追跡ホストテストと自動撮影のAddressGate/SwingPhaseテストを実行。高速カメラ設定の実機動作は未確認。モデルのSHA-256一致確認済み。Android SDK/Gradle環境がないためAPKビルドと実機検証は未実施です。
元のREADME.mdはベースアプリの資料です。統合版についてはこちらを優先してください。
