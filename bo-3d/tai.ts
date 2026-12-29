import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js'
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js'
import type { Object3D } from 'three'

const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder)
export const loadModel = async (url: string): Promise<Object3D> => (await loader.loadAsync(url)).scene
