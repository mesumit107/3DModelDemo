# 3D Model Viewer (Screening Task)

This is a single-activity Android application that loads, displays, and interacts with multiple 3D `.glb` models simultaneously on the screen. It was built using Jetpack Compose and `io.github.sceneview:sceneview` (Filament backend), adhering to the Level 1 technical screening requirements.

## 🚀 Features Implemented
- **Single Activity Architecture:** The entire UI is built using a single `ComponentActivity` and Jetpack Compose (`AppScreen.kt`). There are no Fragments and no multiple screens.
- **Multiple Models:** The app loads `.glb` files from the `assets/models` folder dynamically. You can load all 5 models onto the screen at the same time.
- **Draggable & Resizable Containers:** Each model lives in a virtual 2D bounding box (Container). You can drag it with one finger to move it across the screen, and pinch with two fingers to resize it. The 3D model scales and moves dynamically to stay precisely inside the container's bounds.
- **Interaction vs. Normal Mode:** 
  - **Normal Mode (N):** Dragging moves the container; pinching resizes the container.
  - **Interaction Mode (I):** Dragging rotates the 3D model in space; pinching zooms the 3D model in/out. The container itself remains locked in place.
- **3D Part Labels:** 
  - A custom binary parser (`GlbParser.kt`) directly extracts the JSON chunk from the `.glb` file format.
  - It searches the `nodes` array for `extras.prop` to identify named parts (as required by section 2).
  - Uses Filament's `TransformManager` to retrieve the real-time exact 3D world matrix of that sub-node.
  - Using a custom projection math function (`Choreographer` based frame loop), it projects that 3D coordinate onto the 2D Compose Canvas to draw a line and text label that stays perfectly glued to the 3D part during rotation and zooming.

## ⚡ Performance Optimizations (Crucial)

**The Challenge:** Running 5 independent 3D models on a low-end Android device (2–3 GB RAM) is a massive performance bottleneck. The primary killer of performance is having multiple `SceneView` (or `SurfaceView`) instances, which forces the GPU to manage multiple EGL swap chains and causes catastrophic overdraw and memory bloat.

**My Solution (Single-Scene Architecture):**
To ensure a smooth 30+ FPS on low-end hardware, I deliberately avoided using a `SceneView` per model. 
1. **Global Scene:** I used a single global `SceneView` that covers the entire background of the screen.
2. **Virtual Viewports (Containers):** The "containers" you see and interact with are actually just lightweight 2D Jetpack Compose `Box`es drawn over the 3D scene.
3. **Dynamic Projection Math:** When you drag or resize a 2D container, I use exact perspective projection math to calculate the required 3D `Position` and `Scale` of that model in the global 3D world space. The 3D model visually matches the 2D bounds perfectly.
4. **Unified Rendering:** The device GPU only ever processes one scene, one swap chain, and one render pass, drastically reducing memory usage, thermal throttling, and lag.

## 🛠️ Trade-offs Made
1. **SceneView Versioning:** I used `io.github.sceneview:sceneview:4.84.0` with Kotlin `2.4.0`. Setting up a stable graphics environment meant navigating between deprecated V2 APIs and the modern V4 API. 
2. **Label Projection vs Screen Space UI:** Instead of placing native Android `TextView`s floating over the screen (which incurs Android View hierarchy layout passes and can lag behind the 3D render loop), I opted to draw the labels directly onto a Jetpack Compose `Canvas` synced to the `Choreographer` frame loop. This is much faster, though it required custom matrix-to-screen projection math.

## 🔮 What I Would Improve With More Time
- **Lighting and Shadows:** Currently, the models use default lighting. Adding an HDR environment map (IBL) and enabling soft shadows would make the models look much more realistic.
- **State Persistence:** Saving the position, rotation, and zoom of each model when the app is backgrounded or rotated.
- **Label Collision Detection:** If multiple labels are close together, they currently overlap. I would add a 2D bounding box collision algorithm to push overlapping text labels apart dynamically.

## 📱 Devices Tested On
- Tested on standard Android Studio Emulators (API 33, 34).
- Built to target Min SDK 24 for maximum compatibility on older, low-end devices.

## 📦 Libraries Used
- `io.github.sceneview:sceneview:4.84.0` (3D Engine wrapper around Google's Filament)
- `androidx.compose` BOM `2026.02.01` (UI Toolkit)
- `org.json:json` (Standard library JSON parsing)
