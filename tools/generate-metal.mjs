import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { deflateSync } from 'node:zlib';

const assets = new URL('../app/src/main/assets/Handpan/', import.meta.url);
mkdirSync(assets, { recursive: true });
const tau = 2 * Math.PI;
const clamp = (x, lo=0, hi=1) => Math.min(hi,Math.max(lo,x));
const smooth = (a,b,x) => { const t=clamp((x-a)/(b-a)); return t*t*(3-2*t); };
const sq = x => x*x;
const g = (x,w) => Math.exp(-sq(x/w));
const finishes = [
    {key:'',       metal:[149,110,77], edge:[91,74,62], rough:.31, patina:1.28},
    {key:'_steel', metal:[160,166,168],edge:[90,98,101],rough:.30, patina:.62},
    {key:'_night', metal:[79,91,102],  edge:[62,67,71], rough:.34, patina:.92},
    {key:'_gold',  metal:[175,147,109],edge:[103,88,70],rough:.29, patina:.85},
];

function fields(count) {
    const radius = count === 9 ? .169 : .178;
    const width = count === 9 ? .050 : .045;
    return Array.from({length:count-1},(_,i) => {
        const a = Math.PI/2 + i*tau/(count-1);
        const size = [1.1,.98,1.04,.94,1.02,.93,.97,.89,.92][i];
        return {x:radius*Math.cos(a), z:radius*Math.sin(a), a, major:width*size, minor:width*size*.82};
    });
}

function pressedSurface(x,z,tones) {
    const r=Math.hypot(x,z), ratio=clamp(r/.266,0,.999);
    const shell=.014-.081*(1-Math.sqrt(1-ratio*ratio));
    const central=Math.hypot(x/.071,z/.065);
    let y = shell + .012*g(central,.36) - .0052*g(central-.60,.26) + .0015*g(central-.91,.15);
    for (const f of tones) {
        const dx=x-f.x, dz=z-f.z;
        const u=(dx*Math.cos(f.a)+dz*Math.sin(f.a))/f.major;
        const v=(-dx*Math.sin(f.a)+dz*Math.cos(f.a))/f.minor;
        const d=Math.hypot(u,v);
        if (d > 1.42) continue;
        // Counter-slope around each pressed tone, and a rounded hammer dimple at its center.
        y += (.0075*g(d,.44) - .0044*g(d-.64,.26) + .0014*g(d-.96,.19)) * (1-smooth(1.18,1.42,d));
    }
    return y+(Math.sin(x*155+z*71)*Math.sin(z*141-x*34)+.48*Math.sin(x*383+z*298))*.000095;
}

function normalGeometry(count) {
    const positions=[], normals=[], uv=[], primary=[], rim=[];
    const segments=192;
    const tones=fields(count);
    function grid(rows, sample, triangles, invert=false) {
        const base=positions.length/3;
        for(let row=0; row<=rows; row++) {
            for(let j=0; j<=segments; j++) {
                const p=sample(row/rows,j/segments*tau);
                positions.push(...p);
                uv.push(.5+p[0]/.54,.5+p[2]/.54);
                normals.push(0,0,0);
                if(row===0 || j===0) continue;
                const b=base+row*(segments+1)+j;
                const a=b-segments-2, c=b-segments-1, d=b-1;
                if (invert) triangles.push(a,d,c,c,d,b);
                else triangles.push(a,c,d,c,b,d);
            }
        }
    }
    const edge=.2577;
    grid(89,(t,a)=>{
        const r=.00001+t*(edge-.00001), x=Math.cos(a)*r, z=Math.sin(a)*r;
        return [x,pressedSurface(x,z,tones),z];
    },primary);
    // Folded shells meet at a thin, dark metal join. The lower shell ends in a rolled Gu port.
    const join=[ [edge,-.045], [.259,-.049], [.2592,-.052], [.2584,-.0545], [.2568,-.0556] ];
    const bottom=[
        [.2568,-.0556],[.2538,-.067],[.246,-.085],[.231,-.105],[.21,-.126],[.182,-.145],
        [.148,-.160],[.116,-.170],[.086,-.175],[.060,-.178],[.045,-.179],[.038,-.176],
        [.035,-.171],[.0345,-.164],[.036,-.153],[.040,-.146],
    ];
    const rings=(profile,target)=>grid(profile.length-1,(t,a)=>{
        const [r,y]=profile[Math.round(t*(profile.length-1))];
        return [r*Math.cos(a),y,r*Math.sin(a)];
    },target);
    grid(join.length-1,(t,a)=>{
        const index=Math.round(t*(join.length-1));
        const [r,y]=join[index], x=r*Math.cos(a), z=r*Math.sin(a);
        return [x,index===0?pressedSurface(x,z,tones):y,z];
    },rim);
    rings(bottom,primary);
    // Dark inner wall makes the open port read as depth from a low viewing angle.
    rings([[.040,-.146],[.034,-.143],[.022,-.141],[.00001,-.140]],rim);
    for(const indices of [primary,rim]) {
        for(let i=0;i<indices.length;i+=3) {
            const a=indices[i]*3,b=indices[i+1]*3,c=indices[i+2]*3;
            const x=positions[b]-positions[a],y=positions[b+1]-positions[a+1],z=positions[b+2]-positions[a+2];
            const u=positions[c]-positions[a],v=positions[c+1]-positions[a+1],w=positions[c+2]-positions[a+2];
            for(const p of [a,b,c]) {
                normals[p]+=y*w-z*v; normals[p+1]+=z*u-x*w; normals[p+2]+=x*v-y*u;
            }
        }
    }
    for(let i=0;i<normals.length;i+=3) {
        const len=Math.hypot(normals[i],normals[i+1],normals[i+2])||1;
        normals[i]/=len; normals[i+1]/=len; normals[i+2]/=len;
    }
    return {positions,normals,uv,primary,rim};
}

const crcTable = Array.from({length:256},(_,i)=>{
    for(let j=0;j<8;j++) i=i&1?0xedb88320^(i>>>1):i>>>1;
    return i>>>0;
});
function png(width,height,fn,hasAlpha=false) {
    const channels=hasAlpha ? 4 : 3;
    const data=Buffer.alloc(height*(1+width*channels));
    for(let y=0; y<height; y++) for(let x=0; x<width; x++) {
        const pixel=fn(x,y);
        const at=y*(1+width*channels)+1+x*channels;
        for(let j=0;j<channels;j++) data[at+j]=clamp(Math.round(pixel[j]),0,255);
    }
    function chunk(name,body) {
        const h=Buffer.alloc(8); h.writeUInt32BE(body.length); h.write(name,4);
        let crc=0xffffffff;
        for(const c of Buffer.concat([h.subarray(4),body])) crc=crcTable[(crc^c)&255]^(crc>>>8);
        const tail=Buffer.alloc(4); tail.writeUInt32BE((crc^0xffffffff)>>>0);
        return Buffer.concat([h,body,tail]);
    }
    const header=Buffer.alloc(13); header.writeUInt32BE(width); header.writeUInt32BE(height,4);
    header[8]=8;header[9]=hasAlpha ? 6 : 2;
    return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',header),
        chunk('IDAT',deflateSync(data,{level:8})),chunk('IEND',Buffer.alloc(0))]);
}
function noise(x,y) {
    let h=(Math.imul(x,374761393) ^ Math.imul(y,668265263))|0;
    h=Math.imul(h^(h>>>13),1274126177);
    return ((h^(h>>>16))>>>0)/4294967295;
}
const mapResolution = 512;

// Monoline glyphs for small laser-etched markings. Points use a six-by-eight grid.
const engravingGlyphs = {
    A: [[[0,8],[3,0],[6,8]],[[1.25,5.5],[4.75,5.5]]],
    B: [[[0,8],[0,0],[3.8,0],[5.3,0.8],[5.5,2.5],[4.5,3.8],[0,3.8]],
        [[4.5,3.8],[5.9,4.7],[5.9,6.6],[4.5,8],[0,8]]],
    C: [[[6,1],[4.6,0],[2,0],[0.4,1.5],[0,3],[0,5],[0.4,6.5],[2,8],[4.6,8],[6,7]]],
    D: [[[0,0],[3.3,0],[5.4,1.3],[6,3],[6,5],[5.4,6.7],[3.3,8],[0,8],[0,0]]],
    E: [[[6,0],[0,0],[0,8],[6,8]],[[0,3.8],[4.7,3.8]]],
    F: [[[6,0],[0,0],[0,8]],[[0,3.8],[4.7,3.8]]],
    G: [[[6,1],[4.6,0],[2,0],[0.4,1.5],[0,3],[0,5],[0.4,6.5],[2,8],[4.6,8],[6,6.9],[6,4.4],[3.6,4.4]]],
    '1': [[[1,1.7],[3.1,0],[3.1,8]],[[1,8],[5.2,8]]],
    '2': [[[0.1,1.2],[1.8,0],[4.1,0],[5.8,1.4],[5.8,3.2],[0,8],[6,8]]],
    '3': [[[0.2,0.9],[1.6,0],[4.4,0],[5.7,1.1],[5.7,2.5],[4.5,3.8],[2.8,3.8]],
        [[4.5,3.8],[5.9,4.9],[5.9,6.5],[4.5,8],[1.5,8],[0.2,7.1]]],
    '4': [[[4.5,8],[4.5,0],[0,5.4],[6,5.4]]],
    '5': [[[5.7,0],[0.7,0],[0.5,3.8],[2.3,3.2],[4.2,3.2],[5.8,4.4],[5.8,6.5],[4.2,8],[1.5,8],[0,7]]],
    '6': [[[5.6,1],[4.1,0],[2,0.3],[0.5,2],[0,4.2],[0,6.2],[1.5,8],[4.2,8],[5.9,6.6],
        [5.9,4.8],[4.5,3.6],[2,3.6],[0,5]]],
    '7': [[[0,0],[6,0],[2.7,8]]],
    '♭': [[[0.8,0],[0.8,7],[3.1,5.6],[3.5,4.3],[2.7,3.5],[1.8,3.5],[0.8,4.4]]],
};

function stampLine(mask,x0,y0,x1,y1,inner=.54,outer=1.25) {
    const dx=x1-x0, dy=y1-y0, lengthSquared=dx*dx+dy*dy;
    for (let y=Math.floor(Math.min(y0,y1)-2); y<=Math.ceil(Math.max(y0,y1)+2); y++) {
        for (let x=Math.floor(Math.min(x0,x1)-2); x<=Math.ceil(Math.max(x0,x1)+2); x++) {
            const t=lengthSquared ? clamp(((x+.5-x0)*dx+(y+.5-y0)*dy)/lengthSquared) : 0;
            const distance=Math.hypot(x+.5-x0-t*dx,y+.5-y0-t*dy);
            const pixel=y*mapResolution+x;
            mask[pixel]=Math.max(mask[pixel],1-smooth(inner,outer,distance));
        }
    }
}

function engravingMask(count, labels) {
    const mask = new Float32Array(mapResolution ** 2);
    const positions = [{x:0,z:0}, ...fields(count)];
    for (const [index, field] of positions.entries()) {
        const [label, octave] = labels[index];
        const characters = Array.from(label);
        const advance = characters.map(character => character === '♭' ? 4.6 : 7.8);
        const height = index === 0 ? 19 : 17;
        const scale = height / 8;
        const width = (advance.reduce((sum,value) => sum+value, 0)-1.8)*scale;
        const centerX = (.5+field.x/.54)*mapResolution;
        const centerY = (.5+(field.z+.014)/.54)*mapResolution;
        const top = centerY-height/2;
        let left = centerX-width/2;
        for (const [characterIndex, character] of characters.entries()) {
            const strokes = engravingGlyphs[character];
            if (!strokes) throw Error('Missing engraving glyph for '+character);
            for (const stroke of strokes) {
                for (let point=1; point<stroke.length; point++) {
                    const [ax,ay] = stroke[point-1];
                    const [bx,by] = stroke[point];
                    const x0=left+ax*scale, y0=top+ay*scale;
                    const x1=left+bx*scale, y1=top+by*scale;
                    stampLine(mask,x0,y0,x1,y1);
                }
            }
            left += advance[characterIndex]*scale;
        }
        if (octave !== 0) {
            const x=left-(advance.at(-1)-3)*scale;
            const y=octave>0 ? top-4 : top+height+4;
            stampLine(mask,x,y,x,y,1,1.8);
        }
    }
    return mask;
}

function makeMaps(finish, engraving) {
    const res=mapResolution;
    function grain(x,y) {
        const u=x-res/2, v=y-res/2, r=Math.hypot(u,v), a=Math.atan2(v,u);
        const cloud=.50*Math.sin(.025*u+.012*v)*Math.sin(.024*v-.008*u)
            +.28*Math.cos(.048*u-.014*v+.8)*Math.sin(.040*v+.013*u)+.22*Math.sin(.083*u+.067*v);
        const brush=.62*Math.sin(2.06*r+3.27*Math.sin(3*a))+.38*Math.sin(3.68*r+2.4*a);
        return {cloud,brush,r,a,random:noise(x,y)-.5};
    }
    const color=png(res,res,(x,y)=>{
        const {cloud,brush,r,a,random}=grain(x,y);
        const edge=smooth(150,241,r);
        const tuningCloud = (Math.cos(a*4+.3)*Math.sin(r*.034)+Math.sin(a*7-r*.02))*.5;
        const shade=1+finish.patina*(.13*cloud-.075*edge+.035*tuningCloud)+.014*brush+.024*random;
        const pixel=y*res+x;
        const mark=engraving?.[pixel] ?? 0;
        const bevel=engraving ? Math.max(0,(engraving[pixel-res-1]??0)-mark) : 0;
        return finish.metal.map((value,i)=>{
            const base=value*shade+cloud*[4,0,-5][i]*finish.patina;
            const etch=finish.key==='_night' ? 32+5*i : -base*.37;
            return base+mark*etch+bevel*9;
        });
    });
    const rough=png(res,res,(x,y)=>{
        const {cloud,brush,random}=grain(x,y);
        const mark=engraving?.[y*res+x] ?? 0;
        return [255,clamp(finish.rough+.059*cloud+.012*brush+.024*random+.10*mark)*255,237-20*mark];
    });
    return [color,rough];
}

function writeGlb(name,geometry,finish,maps) {
    const gltf={asset:{version:'2.0',generator:'Handpan MR sculpted steel'},scene:0,scenes:[{nodes:[0]}],
        nodes:[{mesh:0}],meshes:[],bufferViews:[],accessors:[],buffers:[],materials:[
            {name:'Satin steel',pbrMetallicRoughness:{baseColorTexture:{index:0},
                metallicRoughnessTexture:{index:1},metallicFactor:1,roughnessFactor:1}},
            {name:'Dark rolled seam',pbrMetallicRoughness:{
                baseColorFactor:[...finish.edge.map(c=>Math.pow(c/255,2.2)),1],
                metallicFactor:.78,roughnessFactor:.42}},
        ],samplers:[{magFilter:9729,minFilter:9987,wrapS:33071,wrapT:33071}],textures:[],images:[]};
    const chunks=[];
    let used=0;
    function view(buf,target) {
        const index=gltf.bufferViews.length;
        gltf.bufferViews.push({buffer:0,byteOffset:used,byteLength:buf.length,...(target?{target}:{})});
        const padding=(4-buf.length%4)%4;
        chunks.push(buf,Buffer.alloc(padding));
        used+=buf.length+padding;
        return index;
    }
    function access(array,type,target,limits={}) {
        const components=type==='VEC3'?3:type==='VEC2'?2:1;
        const data=target===34963?new Uint16Array(array):new Float32Array(array);
        const index=gltf.accessors.length;
        gltf.accessors.push({bufferView:view(Buffer.from(data.buffer),target),type,
            componentType:target===34963?5123:5126,count:data.length/components,...limits});
        return index;
    }
    if(geometry.positions.length/3>=65536) throw Error('Index overflow');
    const bounds={min:[Infinity,Infinity,Infinity],max:[-Infinity,-Infinity,-Infinity]};
    for(let i=0;i<geometry.positions.length;i++){
        const axis=i%3, v=geometry.positions[i];
        bounds.min[axis]=Math.min(v,bounds.min[axis]);bounds.max[axis]=Math.max(v,bounds.max[axis]);
    }
    const attributes={POSITION:access(geometry.positions,'VEC3',34962,bounds),
        NORMAL:access(geometry.normals,'VEC3',34962),TEXCOORD_0:access(geometry.uv,'VEC2',34962)};
    gltf.meshes.push({primitives:[geometry.primary,geometry.rim].map((data,material)=>
        ({attributes,indices:access(data,'SCALAR',34963),material}))});
    maps.forEach((map,source)=>{
        gltf.images.push({bufferView:view(map),mimeType:'image/png'});
        gltf.textures.push({sampler:0,source});
    });
    saveGlb(name, gltf, Buffer.concat(chunks, used));
}

function saveGlb(name, gltf, binary) {
    gltf.buffers = [{byteLength:binary.length}];
    const json=Buffer.from(JSON.stringify(gltf));
    const metadata=Buffer.concat([json,Buffer.alloc((4-json.length%4)%4,32)]);
    const header=Buffer.alloc(12); header.write('glTF');header.writeUInt32LE(2,4);
    header.writeUInt32LE(28+metadata.length+binary.length,8);
    const block=(length,type)=>{const b=Buffer.alloc(8);b.writeUInt32LE(length);b.writeUInt32LE(type,4);return b;};
    writeFileSync(new URL(name,assets),Buffer.concat([
        header,block(metadata.length,0x4e4f534a),metadata,block(binary.length,0x004e4942),binary,
    ]));
}

function studioHdr() {
    const width=256,height=128;
    const chunks=[Buffer.from('#?RADIANCE\nFORMAT=32-bit_rle_rgbe\n\n-Y 128 +X 256\n')];
    function lamp(az,el,w,h,strength,color) { return {az,el,w,h,strength,color}; }
    const sources=[
        lamp(-1.05,.73,.52,.24,7.2,[1,.94,.85]),
        lamp(1.85,.45,.32,.55,3.7,[.81,.90,1]),
        lamp(.35,1.16,1.05,.20,2.25,[1,1,1]),
        lamp(-2.85,.12,.70,.34,1.05,[1,.81,.66]),
    ];
    for(let row=0;row<height;row++){
        const scan=[[],[],[],[]], el=(.5-(row+.5)/height)*Math.PI;
        for(let col=0;col<width;col++){
            const az=((col+.5)/width-.5)*tau;
            const base=.09+.23*smooth(-.55,.95,el);
            const v=[base,base*1.025,base*1.07];
            for(const l of sources){
                const delta=Math.atan2(Math.sin(az-l.az),Math.cos(az-l.az));
                const power=l.strength*g(delta,l.w)*g(el-l.el,l.h);
                for(let c=0;c<3;c++) v[c]+=power*l.color[c];
            }
            const exponent=Math.floor(Math.log2(Math.max(...v)))+1;
            const rate=256/Math.pow(2,exponent);
            v.forEach((c,n)=>scan[n].push(clamp(Math.floor(c*rate),0,255)));
            scan[3].push(exponent+128);
        }
        chunks.push(Buffer.from([2,2,width>>8,width&255]));
        for(const channel of scan) for(let x=0;x<width;x+=128) {
            chunks.push(Buffer.from([128,...channel.slice(x,x+128)]));
        }
    }
    writeFileSync(new URL('steel_studio.hdr',assets),Buffer.concat(chunks));
}

function writePracticeGlow(count, texture) {
    const tones = fields(count);
    const center = {x:0, z:0, a:0, major:.071, minor:.065};
    const divisions = 32;
    for (const [note, field] of [center, ...tones].entries()) {
        const positions = [], uv = [], indices = [];
        const min = [Infinity, Infinity, Infinity], max = [-Infinity, -Infinity, -Infinity];
        const c = Math.cos(field.a), s = Math.sin(field.a);
        for (let row=0; row<=divisions; row++) {
            for (let col=0; col<=divisions; col++) {
                const u = col/divisions, v = row/divisions;
                const dx = (2*u-1)*field.major, dz = (2*v-1)*field.minor;
                const x = field.x + dx*c - dz*s, z = field.z + dx*s + dz*c;
                // Match the steel mesh, with a small clearance for the shell's strike motion.
                const p = [x, pressedSurface(x,z,tones)+.0013, z].map(Math.fround);
                positions.push(...p);
                uv.push(u, v);
                for (const [axis, value] of p.entries()) {
                    min[axis] = Math.min(min[axis], value);
                    max[axis] = Math.max(max[axis], value);
                }
                if (row===0 || col===0) continue;
                const end = row*(divisions+1)+col;
                const topLeft = end-divisions-2;
                indices.push(topLeft, end-1, topLeft+1, topLeft+1, end-1, end);
            }
        }
        const data = [
            Buffer.from(new Float32Array(positions).buffer),
            Buffer.from(new Float32Array(uv).buffer),
            Buffer.from(new Uint16Array(indices).buffer),
            texture,
        ];
        let offset=0;
        const bufferViews=data.map((buffer) => {
            const view = {buffer:0, byteOffset:offset, byteLength:buffer.length};
            offset += buffer.length;
            return view;
        });
        const binary = Buffer.concat([...data, Buffer.alloc((4-offset%4)%4)]);
        saveGlb(`practice_glow_${count}_${note}.glb`, {
            asset:{version:'2.0'}, scene:0, scenes:[{nodes:[0]}], nodes:[{mesh:0}],
            extensionsUsed:['KHR_materials_unlit'],
            meshes:[{primitives:[{attributes:{POSITION:0,TEXCOORD_0:1},indices:2,material:0}]}],
            materials:[{
                alphaMode:'BLEND',
                extensions:{KHR_materials_unlit:{}},
                pbrMetallicRoughness:{baseColorTexture:{index:0},metallicFactor:0,roughnessFactor:1},
            }],
            images:[{bufferView:3,mimeType:'image/png'}], textures:[{source:0,sampler:0}],
            samplers:[{magFilter:9729,minFilter:9729,wrapS:33071,wrapT:33071}],
            bufferViews,
            accessors:[
                {bufferView:0,componentType:5126,count:positions.length/3,type:'VEC3',min,max},
                {bufferView:1,componentType:5126,count:uv.length/2,type:'VEC2'},
                {bufferView:2,componentType:5123,count:indices.length,type:'SCALAR'},
            ],
        }, binary);
    }
}

const glowTexture = png(128,128,(x,y)=>{
    const r = Math.hypot((x+.5)/64-1, (y+.5)/64-1);
    const strength = (.13*g(r,.71)+.30*g(r-.68,.22))*(1-smooth(.77,.98,r));
    return [255,214,153,255*strength];
}, true);
const engravingOnly = process.argv.includes('--engraving-only');
const numberedOnly = process.argv.includes('--numbered-only');
const partialEngraving = engravingOnly || numberedOnly;
if (!partialEngraving) {
    for (const count of [9,10]) writePracticeGlow(count, glowTexture);
}
if (!process.argv.includes('--glow-only')) {
    const practiceSource = readFileSync(new URL(
        '../app/src/main/java/com/atian/handpanmr/content/Practice.kt', import.meta.url,
    ), 'utf8');
    const noteList = practiceSource.match(/^internal val noteNames = listOf\(([^\r\n]+)\)$/m);
    if (!noteList) throw Error('Could not read the runtime note names');
    const noteNames = JSON.parse('['+noteList[1]+']');
    const meshes = new Map([9,10].map(count=>[count,normalGeometry(count)]));
    const labelSets = [];
    if (!numberedOnly) labelSets.push(['_engraved',noteNames.map(name=>[name,0])]);
    if (!engravingOnly) {
        const labels = [...practiceSource.matchAll(/NumberedNote\("([^"]+)", (-?\d+)\)/g)]
            .map(([,label,octave])=>[label,Number(octave)]);
        if (labels.length !== noteNames.length) throw Error('Numbered and named note counts differ');
        labelSets.push(['_numbered',labels]);
    }
    const masks = labelSets.map(([suffix,labels])=>[suffix,new Map([9,10].map(count=>[count,engravingMask(count,labels)]))]);
    for(const finish of finishes) {
        const plain = partialEngraving ? null : makeMaps(finish);
        for(const [count,mesh] of meshes) {
            const name = 'steel_'+count+finish.key;
            if (plain) writeGlb(name+'.glb',mesh,finish,plain);
            for (const [suffix,mask] of masks) writeGlb(name+suffix+'.glb',mesh,finish,makeMaps(finish,mask.get(count)));
        }
    }
    if (!partialEngraving) studioHdr();
}
