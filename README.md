# Custom Player Model MOD for Minecraft 1.12.2

Minecraft 1.12.2 のプレイヤーモデルをカスタム 3D モデルに置き換える Forge MOD です。
PMX / VRM / glTF / OBJ 形式に対応し、GPU スキニングによる高性能レンダリングを実現します。

---

## 主な機能

| 機能 | 状態 | 説明 |
|------|------|------|
| モデル読み込み | ✅ | PMX / VRM / glTF / OBJ 形式対応 |
| トゥーンシェーディング | ✅ | マルチライト・リムライト・スペキュラ・PBR 風パラメータ |
| GPU スキニング | ✅ | Palette (uniform 配列) / Texture (float テクスチャ) 両対応 |
| CPU スキニング | ✅ | SDEF メッシュ用フォールバック |
| VBO レンダリング | ✅ | インターリーブ 64bytes/vertex + IBO + 動的モルフ VBO |
| GPU アウトライン | ✅ | ボーンスキニング対応バックフェイス押し出し |
| モルフターゲット | ✅ | 表情・ブレンドシェイプ対応 |
| VMD モーション | ✅ | MMD 形式アニメーション (ベジエ補間) |
| VRM SpringBone | ✅ | Verlet ベース揺れ物物理演算 |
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
cd custmmodelmod
./gradlew build
```

ビルド成果物は `build/libs/` に出力されます。

---

## 使い方

### モデルの配置

カスタムモデルファイルを以下のディレクトリに配置してください：

```
.minecraft/custommodelmod/
├── model.pmx          (PMX形式)
├── model.vrm          (VRM形式)
├── model.glb          (glTF Binary形式)
├── model.gltf         (glTF形式)
├── model.obj          (OBJ形式)
└── textures/          (テクスチャファイル)
```

### コマンド

ゲーム内で `/cpm` コマンドを使用して設定を変更できます。

```
/cpm reload                  モデルを再読み込み
/cpm set skinning_mode 0     スキニングモード: 自動 (GPU優先)
/cpm set skinning_mode 1     スキニングモード: CPU のみ
/cpm set skinning_mode 2     スキニングモード: GPU Palette
/cpm set skinning_mode 3     スキニングモード: GPU Texture
```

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
src/main/java/com/example/custommodelmod/
├─ config/
│  └─ ModConfig.java                 設定管理
├─ model/
│  ├─ ModelData.java                 メッシュ・ボーン・モルフデータ構造
│  ├─ ModelManager.java              モデルライフサイクル管理
│  ├─ gltf/GltfLoader.java          glTF/GLB/VRM ローダー
│  ├─ mmd/BoneAnimator.java         ボーンアニメーション + CPU スキニング
│  ├─ mmd/VmdLoader.java            VMD モーション読み込み
│  ├─ obj/ObjLoader.java            OBJ ローダー
│  └─ vrm/VrmLoader.java            VRM ローダー
├─ render/
│  ├─ CustomPlayerRenderer.java      メインレンダーオーケストレーター
│  ├─ GpuSkinningRenderer.java       GPU スキニング + VBO + アウトライン
│  ├─ ToonShaderManager.java         トゥーンシェーダー管理
│  ├─ GpuMeshRenderer.java           ディスプレイリストキャッシュ (CPU パス)
│  └─ PlayerRenderHandler.java       レイヤー復元管理
├─ event/
│  └─ ReloadCommand.java             /cpm コマンド処理
└─ gui/
   └─ KeyBindings.java               キーバインド設定
```

---

## 設定項目

設定は `.minecraft/config/custommodelmod.cfg` に保存されます。

### スキニング

| 設定 | デフォルト | 説明 |
|------|-----------|------|
| `skinningMode` | 0 (AUTO) | 0=自動, 1=CPU, 2=GPU Palette, 3=GPU Texture |

### トゥーンシェーディング

| 設定 | デフォルト | 説明 |
|------|-----------|------|
| `toonLevels` | 4 | 陰影の段階数 |
| `toonShadowBrightness` | 0.4 | 影の明るさ |
| `toonRimPower` | 0.3 | リムライトの強さ |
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
| `physicsMode` | 0 (OFF) | 0=OFF, 1=Spring |
| `physicsGravity` | -9.8 | 重力加速度 |
| `physicsStiffness` | 1.0 | バネ剛性 |

---

## デバッグ

- **F3** キーで FPS カウンター表示
- **logs/latest.log** でシェーダーコンパイルエラーを確認
- `"GPU skinning initialized"` メッセージで GPU パスの有効化を確認
- `"fallback to CPU"` メッセージで CPU フォールバックを確認

---

## 技術詳細

詳しいアーキテクチャドキュメントは以下を参照してください：

- [`docs/GPU_SKINNING.md`](docs/GPU_SKINNING.md) — GPU スキニングの実装詳細
- [`changelog.log`](changelog.log) — 変更履歴

---

## ライセンス

LICENSE.txt を参照してください。
