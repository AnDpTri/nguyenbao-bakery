import * as T from 'three'
import type { Cake, Look, View } from './canh.ts'
import { FOV } from './canh.ts'

/** Số ngẫu nhiên rải đều: vài lần chiếu đầu đã phủ kín, chiếu thêm thì mịn dần. */
const spread = (i: number, a: number) => (.5 + i * a) % 1
const G = [.7548776662, .5698402909, .6180339887]

const QUAD = 'varying vec2 u; void main(){ u = uv; gl_Position = vec4(position.xy, 0., 1.); }'
const ADD = 'uniform sampler2D t; uniform float c, a; varying vec2 u; void main(){ vec4 p = texture2D(t, u); gl_FragColor = vec4(p.rgb * c, p.a * a); }'
/** Khronos PBR Neutral: giữ đúng màu kem và màu trái cây, chỉ nén chỗ quá sáng. */
const SHOW = `uniform sampler2D t; uniform float straight; varying vec2 u;
vec3 neutral(vec3 c){ float s = .76, d = .15, x = min(c.r, min(c.g, c.b)), o = x < .08 ? x - 6.25 * x * x : .04; c -= o;
  float p = max(c.r, max(c.g, c.b)); if (p < s) return c; float D = 1. - s, n = 1. - D * D / (p + D - s); c *= n / p;
  return mix(c, vec3(n), 1. - 1. / (d * (p - n) + 1.)); }
void main(){ vec4 p = texture2D(t, u); float a = clamp(p.a, 0., 1.); vec3 c = a > .0005 ? neutral(max(p.rgb / a, 0.)) : vec3(0.);
  c = mix(12.92 * c, 1.055 * pow(max(c, vec3(.0031308)), vec3(1. / 2.4)) - .055, step(vec3(.0031308), c)); gl_FragColor = vec4(straight > .5 ? c : c * a, a); }`

/** Bỏ hẳn những mặt nằm trọn dưới mặt đế, để đế giấy vuông không để lại vệt. */
function dropBelow(o: T.Mesh, y: number) {
  const g = o.geometry as T.BufferGeometry, ix = g.index, p = g.attributes.position; if (!ix) return
  const v = new T.Vector3(), low = new Uint8Array(p.count)
  for (let i = 0; i < p.count; i++) low[i] = v.fromBufferAttribute(p, i).applyMatrix4(o.matrixWorld).y < y ? 1 : 0
  const src = ix.array, out = new Uint32Array(src.length); let n = 0
  for (let i = 0; i < src.length; i += 3) {
    if (low[src[i]] && low[src[i + 1]] && low[src[i + 2]]) continue
    out[n++] = src[i]; out[n++] = src[i + 1]; out[n++] = src[i + 2]
  }
  if (n < src.length) g.setIndex(new T.BufferAttribute(out.slice(0, n), 1))
}

type Shot = { lamp: number; c: number; shadow: number; seed: number }

/**
 * Phim trường. Mỗi khung là nhiều lần chiếu cộng lại, mỗi lần một ngọn đèn lệch đi một chút, nên bóng mềm như chụp thật.
 * Nền trong suốt, bóng đổ là màu đen mờ, đặt lên trang màu nào cũng liền.
 */
export class Studio {
  readonly r: T.WebGLRenderer
  private scene = new T.Scene()
  private cam = new T.PerspectiveCamera(FOV, 1, .1, 60)
  private lamp = new T.DirectionalLight('#fff', 1)
  private pivot = new T.Group()
  private floor = new T.ShadowMaterial({ color: '#000' })
  private plate = new T.MeshStandardMaterial({ roughness: .32 })
  private skin: T.MeshStandardMaterial[] = []
  private flat = new T.OrthographicCamera(-1, 1, 1, -1, 0, 1)
  private quad = new T.Mesh(new T.PlaneGeometry(2, 2))
  private quadScene = new T.Scene().add(this.quad)
  private one = new T.WebGLRenderTarget(1, 1, { type: T.HalfFloatType, samples: 4 })
  private sum = new T.WebGLRenderTarget(1, 1, { type: T.FloatType })
  private add = new T.ShaderMaterial({ uniforms: { t: { value: null }, c: { value: 1 }, a: { value: 1 } }, vertexShader: QUAD, fragmentShader: ADD,
    blending: T.CustomBlending, blendSrc: T.OneFactor, blendDst: T.OneFactor, blendSrcAlpha: T.OneFactor, blendDstAlpha: T.OneFactor, depthTest: false, depthWrite: false })
  private show = new T.ShaderMaterial({ uniforms: { t: { value: null }, straight: { value: 0 } }, vertexShader: QUAD, fragmentShader: SHOW, blending: T.NoBlending, depthTest: false, depthWrite: false })
  private look!: Look
  private env: T.Texture
  private yaw0 = 0
  size: [number, number] = [1, 1]

  constructor(canvas: HTMLCanvasElement) {
    const r = this.r = new T.WebGLRenderer({ canvas, alpha: true, premultipliedAlpha: true, antialias: false, powerPreference: 'high-performance' })
    r.shadowMap.enabled = true; r.shadowMap.type = T.PCFShadowMap; r.setClearColor(0, 0); r.localClippingEnabled = true
    const c = this.lamp.shadow.camera; c.left = c.bottom = -3; c.right = c.top = 3; c.near = .5; c.far = 18
    this.lamp.shadow.mapSize.set(2048, 2048); this.lamp.shadow.bias = -.0005; this.lamp.shadow.normalBias = .009; this.lamp.castShadow = true
    const ground = new T.Mesh(new T.PlaneGeometry(40, 40).rotateX(-Math.PI / 2), this.floor); ground.receiveShadow = true
    this.scene.add(this.lamp, this.lamp.target, ground, this.disc(), this.pivot)
    this.env = this.softboxes()
    this.scene.environment = this.env
    this.quad.frustumCulled = false
  }

  /** Đĩa tròn thấp thay cho đế giấy vuông. */
  private disc() {
    const R = 1.06, h = .05, b = .022, p: T.Vector2[] = [new T.Vector2(0, 0), new T.Vector2(R - .12, 0)]
    for (let i = 0; i <= 10; i++) { const a = i / 10 * Math.PI; p.push(new T.Vector2(R - b + Math.sin(a) * b, h - b - Math.cos(a) * b)) }
    p.push(new T.Vector2(0, h))
    const m = new T.Mesh(new T.LatheGeometry(p, 160), this.plate); m.castShadow = m.receiveShadow = true; m.position.y = 0
    return m
  }

  /** Hai tấm đèn vải lớn, chỉ để có vệt sáng trên trái cây và sốt. */
  private softboxes() {
    const s = new T.Scene(); s.background = new T.Color(.34, .32, .3)
    const box = (x: number, y: number, z: number, w: number, h: number, i: number) => {
      const m = new T.Mesh(new T.PlaneGeometry(w, h), new T.MeshBasicMaterial({ color: new T.Color(i, i * .97, i * .92), side: T.DoubleSide })); m.position.set(x, y, z); m.lookAt(0, 0, 0); s.add(m)
    }
    box(-5, 4, 3, 4, 5, 8); box(6, 2, 2, 2, 6, 3); box(0, 7, 0, 6, 6, 2.4); box(2, 2, -6, 8, 2, 3)
    const g = new T.PMREMGenerator(this.r), t = g.fromScene(s, .03).texture; g.dispose()
    return t
  }

  /** Đặt bánh lên đĩa, bỏ bánh cũ. Dùng được cho cả bản nhẹ và bản gốc vì hai bản cùng toạ độ. */
  put(model: T.Object3D, cake: Cake) {
    this.clearCake(); model.updateMatrixWorld(true)
    const clip = new T.Plane(new T.Vector3(0, 1, 0), -.051)
    model.traverse(o => {
      if (!(o instanceof T.Mesh)) return
      dropBelow(o, cake.cut); o.castShadow = o.receiveShadow = true
      for (const m of (Array.isArray(o.material) ? o.material : [o.material]) as T.MeshStandardMaterial[]) {
        m.clippingPlanes = [clip]; m.clipShadows = true; m.side = T.DoubleSide
        // Mô hình dựng từ ảnh chụp nên màu hơi tối, nâng lên để kem trắng ra trắng
        m.color.setScalar(1.06); m.emissive.set('#fff0e6'); m.emissiveMap = m.map; m.normalScale?.setScalar(.65)
        if (m.map) m.map.anisotropy = 8
        this.skin.push(m)
      }
    })
    model.position.set(-cake.mid[0], -cake.cut, -cake.mid[1])
    this.pivot.scale.setScalar(cake.scale); this.pivot.position.y = .05; this.pivot.add(model)
    this.yaw0 = cake.yaw
    if (this.look) this.light(this.look)
  }

  private clearCake() {
    for (const o of [...this.pivot.children]) { this.pivot.remove(o); o.traverse(m => { if (m instanceof T.Mesh) m.geometry.dispose() }) }
    for (const m of this.skin) { m.map?.dispose(); m.normalMap?.dispose(); m.roughnessMap?.dispose(); m.metalnessMap?.dispose(); m.dispose() }
    this.skin = []
  }

  light(look: Look) {
    this.look = look; this.plate.color.set(look.plate)
    this.scene.environmentIntensity = look.env
    for (const m of this.skin) m.emissiveIntensity = look.glow
  }

  resize(w: number, h: number) {
    if (this.size[0] === w && this.size[1] === h) return
    this.size = [w, h]; this.r.setSize(w, h, false); this.one.setSize(w, h); this.sum.setSize(w, h)
  }

  aim(v: View) {
    const [w, h] = this.size, p = v.pitch * Math.PI / 180, c = this.cam
    this.pivot.rotation.y = (v.yaw + this.yaw0) * Math.PI / 180
    c.aspect = w / h; c.fov = 2 * Math.atan(Math.tan(FOV * Math.PI / 360) / v.zoom) * 180 / Math.PI
    c.position.set(v.at[0], v.at[1] + Math.sin(p) * v.dist, v.at[2] + Math.cos(p) * v.dist); c.lookAt(...v.at)
    this.off = [-v.shift[0] * w, v.shift[1] * h]
  }
  private off: [number, number] = [0, 0]

  /** Danh sách lần chiếu: `n` lần cho đèn, thêm vài lần cho ánh sáng nền. Xáo trộn để dừng ở đâu cũng cân. */
  private plan(n: number): Shot[] {
    const { lamps, dome } = this.look, out: Shot[] = [], base = Math.max(1, Math.round(n / 8))
    const domeN = Math.max(1, Math.round(n * (1 - lamps.reduce((s, l) => s + l.share, 0))))
    const put = (lamp: number, k: number, shadow: number) => { for (let i = 0; i < k; i++) out.push({ lamp, c: 1 / k, shadow, seed: i }) }
    lamps.forEach((l, i) => put(i, Math.max(1, Math.round(n * l.share)), l.shadow)); put(-1, domeN, dome.shadow); put(-2, base, 0)
    for (const s of out) s.shadow *= out.length * s.c
    return out
  }

  private shoot(s: Shot, total: number, i: number) {
    const L = this.lamp, k = s.seed, a = spread(k, G[0]), b = spread(k, G[1]), d = spread(k, G[2])
    L.visible = s.lamp !== -2; this.scene.environmentIntensity = s.lamp === -2 ? this.look.env : 0
    for (const m of this.skin) m.emissiveIntensity = s.lamp === -2 ? this.look.glow : 0
    if (s.lamp >= 0) {
      const l = this.look.lamps[s.lamp]
      L.color.set(l.color); L.intensity = l.power; L.shadow.radius = 3; L.position.set(l.from[0] + (a - .5) * 2 * l.soft, l.from[1] + (b - .5) * 2 * l.soft, l.from[2] + (d - .5) * 2 * l.soft)
    } else if (s.lamp === -1) {
      const n = Math.round(1 / s.c), up = Math.sqrt(1 - (k + .5) / n * .6), out = Math.sqrt(1 - up * up), t = 2 * Math.PI * d
      L.color.set(this.look.dome.color); L.intensity = this.look.dome.power; L.shadow.radius = 9; L.position.set(Math.cos(t) * out * 8, up * 8, Math.sin(t) * out * 8)
    }
    this.floor.opacity = s.shadow
    const [w, h] = this.size, j = total > 4 ? 1 : 0
    this.cam.setViewOffset(w, h, this.off[0] + (spread(i, G[0]) - .5) * j, this.off[1] + (spread(i, G[1]) - .5) * j, w, h)
    this.r.setRenderTarget(this.one); this.r.clear(); this.r.render(this.scene, this.cam)
    this.add.uniforms.t.value = this.one.texture; this.add.uniforms.c.value = s.c; this.add.uniforms.a.value = 1 / total
    this.pass(this.add, this.sum)
  }

  private pass(m: T.ShaderMaterial, to: T.WebGLRenderTarget | null) {
    const auto = this.r.autoClear; this.r.autoClear = false; this.quad.material = m; this.r.setRenderTarget(to); this.r.render(this.quadScene, this.flat); this.r.autoClear = auto
  }

  /** Chụp trọn một khung với `n` lần chiếu rồi đưa lên canvas. */
  frame(n: number) {
    const p = this.plan(n)
    this.r.setRenderTarget(this.sum); this.r.clear()
    p.forEach((s, i) => this.shoot(s, p.length, i))
    this.present()
  }

  private present(to: T.WebGLRenderTarget | null = null, straight = 0) {
    this.show.uniforms.t.value = this.sum.texture; this.show.uniforms.straight.value = straight
    if (!to) { this.r.setRenderTarget(null); this.r.clear() }
    this.pass(this.show, to)
  }

  /** Chờ card đồ hoạ vẽ xong, để đo đúng thời gian một khung. */
  wait() { const g = this.r.getContext(); g.readPixels(0, 0, 1, 1, g.RGBA, g.UNSIGNED_BYTE, new Uint8Array(4)) }

  /** Điểm ảnh RGBA để lưu thành file (nền trong suốt, chưa nhân độ mờ). */
  pixels() {
    const [w, h] = this.size, t = new T.WebGLRenderTarget(w, h, { type: T.UnsignedByteType }), out = new Uint8Array(w * h * 4)
    this.present(t, 1); this.r.readRenderTargetPixels(t, 0, 0, w, h, out); t.dispose()
    return out
  }

  dispose() {
    this.clearCake(); this.env.dispose(); this.one.dispose(); this.sum.dispose(); this.floor.dispose(); this.plate.dispose(); this.add.dispose(); this.show.dispose()
    this.r.dispose(); this.r.forceContextLoss()
  }
}
