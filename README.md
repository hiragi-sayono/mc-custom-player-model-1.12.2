# Custom Player Model MOD for Minecraft 1.12.2

Minecraft 1.12.2 のプレイヤーモデルをカスタム 3D モデルに置き換える Forge MOD です。
PMX / VRM / glTF / OBJ 形式に対応し、GPU スキニングによる高性能レンダリングを実現します。

---

## 主な機能

| 機能 | 状態 | 説明 |
|------|------|------|
| モデル読み込み | ✅ | PMX / VRM / glTF / OBJ 形式対応 |
| モデル選択 GUI | ✅ | F7 キーでゲーム内からモデルを切り替え |
| トゥーンシェーディング | ✅ | マルチライト・リムライト・スペキュラ・PBR 風パラメータ |
| GPU スキニング | ✅ | Palette (uniform 配列) / Texture (float テクスチャ) 両対応 |
| CPU スキニング | ✅ | SDEF メッシュ用フォールバック |
| VBO レンダリング | ✅ | インターリーブ 64bytes/vertex + IBO + 動的モルフ VBO |
| GPU アウトライン | ✅ | ボーンスキニング対応バックフェイス押し出し |
| モルフターゲット | ✅ | 表情・ブレンドシェイプ対応 |
| VMD モーション | ✅ | MMD 形式アニメーション (ベジエ補間) |
| VMD カメラモーション | ✅ | カメラワーク再生 (`/cpm camera`) |
| アクションモーション | ✅ | 待機/歩行/走行/ジャンプ/ダンス等の状態別 VMD |
| VRM SpringBone | ✅ | Verlet ベース揺れ物の物理演算 |
| マテリアル透過 | ✅ | Alpha Cutoff / Blend / 両面描画 (glTF/VRM) |
| SDEF 変形 | ✅ | 球面変形 (CPU フォールバック) |
| IK ソルバー | 🟡 | 基本実装あり、最適化中 |

---

## 動作環境

- **Minecraft**: 1.12.2
- **Forge**: 14.23.5.2864 以降
- **Java**: 8 以降
- **OpenGL**: 2.1 以上 (GPU スキニング使用時)
- **GLSL**: 120

---

## インストール

1. [Minecraft Forge 1.12.2](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.12.2.html) をインストール
2. ビルド済み JAR を `.minecraft/mods/` に配置
3. Minecraft を起動

## ビルド方法

```bash
git clone https://github.com/hiragi-sayono/mc-custom-player-model-1.12.2
cd mc-custom-player-model-1.12.2
./gradlew build
```

ビルド成果物は `build/libs/` に出力されます。

---

## 使い方

### モデルの配置

カスタムモデルファイルを `.minecraft/custommodelmod/` に配置してください。
サブフォルダは再帰的にスキャンされるため、モデルごとにフォルダを分けられます。
テクスチャや VMD ファイルはモデルと同じフォルダに置くと自動検出されます。

```
.minecraft/custommodelmod/
├── MyModel/
│   ├── model.pmx          (PMX形式)
│   ├── texture.png        (テクスチャ)
│   └── dance.vmd          (VMDモーション)
├── AnotherModel/
│   └── model.vrm          (VRM形式)
├── model.glb              (glTF Binary形式)
├── model.gltf             (glTF形式)
└── model.obj              (OBJ形式)
```

### モデルの選択

**F7** キー (変更可能) でモデル選択 GUI が開きます。使用するモデルは
`custommodelmod.cfg` の `modelFileName` にも保存され、モデルごとの設定は
モデルファイルと同じ場所の `<モデルファイル名>.cfg` に保存されます。

### コマンド

ゲーム内で `/cpm` コマンド (エイリアス: `/custommodelmod`) を使用できます。

```
/cpm reload                  モデル・設定を再読み込み
/cpm info                    現在の設定を表示
/cpm set <項目> <値>          トランスフォーム値を変更
                             (modelScale / scaleX/Y/Z / offsetX/Y/Z / rotationX/Y/Z)
/cpm scale <値>              全体スケール変更のショートカット
/cpm anim <play|pause|frame|speed|info>
                             VMD アニメーション制御
/cpm mapping <list|set|action|pivot|automap|info|reload>
                             ボーン/メッシュマッピング設定 (OBJ/glTF 用)
/cpm camera <on|off|info>    VMD カメラモーション ON/OFF
/cpm dance <on|off>          ダンスモード強制 ON/OFF
/cpm help                    ヘルプを表示
```

#### マッピング設定の例 (OBJ/glTF モデル)

```
/cpm mapping list                          メッシュ/ボーン名を確認
/cpm mapping set head <メッシュ名>          パーツを対応付け
/cpm mapping action walk_vmd <VMDファイル>  アクションVMDを設定
/cpm mapping pivot right_arm 0.5 1.2 0.0   回転ピボットを設定
```

アクションは `idle_vmd / walk_vmd / run_vmd / sneak_vmd / attack_vmd / jump_vmd / swim_vmd / dance_vmd` が指定できます。

---

## レンダリングアーキテクチャ

```
Model Loading (PMX/VRM/glTF/OBJ)
    │
    ├─ Animation (BoneAnimator + VMD motion)
    │   ├─ IK solver
    │   ├─ Grant/Append transforms
    │   └─ VRM SpringBone physics (Verlet)
    │
    ├─ GPU Skinning Path (GpuSkinningRenderer)
    │   ├─ VBO bind (pos + UV + normal + boneIdx + boneWt)
    │   ├─ Bone matrix upload (uniform array or float texture)
    │   ├─ Vertex shader: morph + bone skinning
    │   └─ Fragment shader: full toon shading
    │
    └─ CPU Skinning Fallback (SDEF meshes)
        └─ BoneAnimator.skinVertices()
```

### Per-Mesh GPU/CPU 選択

各メッシュが SDEF 頂点を含むかどうかを個別に判定し、GPU と CPU のハイブリッドレンダリングを実現します。
95% のメッシュが GPU 対応なモデルでも、5% の SDEF メッシュのみ CPU フォールバックとなります。

### マテリアルステート

glTF/VRM マテリアルの以下のプロパティを描画時に自動適用します：

| プロパティ | OpenGL ステート |
|-----------|----------------|
| `doubleSided: true` | `GL_CULL_FACE` 無効 |
| `alphaMode: "MASK"` | `GL_ALPHA_TEST` + `alphaCutoff` |
| `alphaMode: "BLEND"` | `GL_BLEND` (SRC_ALPHA, ONE_MINUS_SRC_ALPHA) |

---

## プロジェクト構成

```
src/main/java/hiragi_sayono/custommodelmod/
├─ CustomModelMod.java               MOD エントリポイント + 非同期ログ
├─ config/
│  ├─ ModConfig.java                 全体設定 (custommodelmod.cfg)
│  └─ ModelConfig.java               モデルごとの設定 (<モデル名>.cfg)
├─ model/
│  ├─ ModelData.java                 メッシュ・ボーン・モルフデータ構造
│  ├─ ModelManager.java              モデルライフサイクル管理
│  ├─ BoneMapping.java               ボーン/メッシュ ↔ MC パーツ対応・アクション VMD
│  ├─ gltf/GltfLoader.java           glTF/GLB ローダー
│  ├─ vrm/VrmLoader.java             VRM ローダー
│  ├─ obj/ObjLoader.java             OBJ ローダー
│  └─ mmd/
│     ├─ PmxLoader.java              PMX ローダー
│     ├─ VmdLoader.java              VMD モーション読み込み
│     ├─ BoneAnimator.java           ボーンアニメーション + CPU スキニング
│     ├─ ActionAnimator.java         状態別アクションモーション制御
│     ├─ SpringBoneSimulator.java    VRM SpringBone 物理 (Verlet)
│     └─ BulletPhysicsWorld.java     剛体物理演算
├─ render/
│  ├─ CustomPlayerRenderer.java      メインレンダーオーケストレーター
│  ├─ GpuSkinningRenderer.java       GPU スキニング + VBO + アウトライン
│  ├─ ToonShaderManager.java         トゥーンシェーダー管理
│  ├─ GpuMeshRenderer.java           ディスプレイリストキャッシュ (CPU パス)
│  ├─ MeshPartAnimator.java          パーツ単位アニメーション (OBJ/glTF 用)
│  ├─ CameraMotionHandler.java       VMD カメラモーション再生
│  └─ PlayerRenderHandler.java       レンダーイベント処理
├─ event/
│  └─ ReloadCommand.java             /cpm コマンド処理
└─ gui/
   ├─ GuiModelSelect.java            モデル選択 GUI (F7)
   ├─ GuiModelConfig.java            モデル設定 GUI
   ├─ ModelScanner.java              モデルディレクトリスキャン
   └─ KeyBindHandler.java            キーバインド処理
```

---

## 設定項目

設定は `.minecraft/config/custommodelmod.cfg` に保存されます。
主な項目は以下のとおりです（一部抜粋）。

### 全般

| 設定 | デフォルト | 説明 |
|------|-----------|------|
| `modelFileName` | player_model.obj | 使用するモデルファイル |
| `textureFileName` | player_texture.png | テクスチャファイル |
| `skinningMode` | 0 (AUTO) | 0=自動, 1=CPU, 2=GPU Palette, 3=GPU Texture |
| `replaceOwnModel` | true | 自分のモデルを置き換える |
| `replaceOtherPlayers` | false | 他プレイヤーのモデルも置き換える |

### トゥーンシェーディング

| 設定 | デフォルト | 説明 |
|------|-----------|------|
| `toonLevels` | 3 | 陰影の段階数 |
| `shadowBrightness` | 0.4 | 影の明るさ |
| `rimPower` | 0.3 | リムライトの強さ |
| `metallic` | 0.0 | 金属感 |
| `roughness` | 0.5 | 粗さ |

### アウトライン

| 設定 | デフォルト | 説明 |
|------|-----------|------|
| `outlineEnabled` | true | アウトライン有効/無効 |
| `outlineWidth` | 0.02 | アウトライン幅 |

### 物理演算

| 設定 | デフォルト | 説明 |
|------|-----------|------|
| `physicsMode` | 1 (Spring) | 0=OFF, 1=Spring, 2=Full |
| `physicsGravity` | -9.8 | 重力加速度 |
| `physicsStiffness` | 1.0 | バネ剛性 |
| `physicsDamping` | 0.4 | 減衰 |

---

## デバッグ

- MOD 専用ログ: `.minecraft/custommodelmod-logs/cpm-latest.log`
  （過去ログは同フォルダに zip 圧縮で保存されます）
- シェーダーコンパイルエラーは `logs/latest.log` でも確認できます
- `"GPU skinning initialized"` メッセージで GPU パスの有効化を確認
- `"fallback to CPU"` メッセージで CPU フォールバックを確認
- `/cpm info` で現在の設定・読み込み状態を表示

---

## 技術詳細

詳しいアーキテクチャドキュメントは以下を参照してください：

- [`docs/GPU_SKINNING.md`](docs/GPU_SKINNING.md) — GPU スキニングの実装詳細
- [`changelog.log`](changelog.log) — 変更履歴

---

## ライセンス

LICENSE.txt を参照してください。
