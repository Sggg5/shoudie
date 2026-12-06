import { readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { join } from 'node:path';

const source = process.argv[2];
if (!source) throw new Error('Pass the extracted FreePats samples directory.');
const raw = new URL('../app/src/main/res/raw/', import.meta.url);
const notes = ['D4', 'A3', 'E4', 'F4', 'G4', 'A4', 'Bb4', 'C5', 'D5'];
const files = readdirSync(source).sort();
const rate = 44100;

function prepare(file) {
    const pcm = execFileSync('ffmpeg', [
        '-v', 'error', '-i', join(source, file), '-f', 's16le', '-ac', '1', '-ar', String(rate), '-',
    ]);
    const data = new Int16Array(pcm.buffer, pcm.byteOffset, pcm.length / 2);
    let peak = 0;
    for (const value of data) peak = Math.max(peak, Math.abs(value));
    if (peak === 0) throw new Error('Silent recording: ' + file);
    let start = data.findIndex(value => Math.abs(value) >= peak * 0.035);
    start = Math.max(0, start - Math.round(rate * 0.002));
    const end = Math.min(data.length, start + Math.round(rate * 4.7));
    let energy = 0;
    const attackSize = Math.min(end - start, Math.round(rate * 0.065));
    for (let i = 0; i < attackSize; i++) energy += data[start+i] ** 2;
    return { file, data: data.subarray(start, end), peak, strength: Math.sqrt(energy / attackSize) };
}

function writeWav(take, path) {
    const output = Buffer.alloc(44 + take.data.length * 2);
    output.write('RIFF'); output.writeUInt32LE(output.length - 8, 4); output.write('WAVEfmt ', 8);
    output.writeUInt32LE(16, 16); output.writeUInt16LE(1, 20); output.writeUInt16LE(1, 22);
    output.writeUInt32LE(rate, 24); output.writeUInt32LE(rate * 2, 28);
    output.writeUInt16LE(2, 32); output.writeUInt16LE(16, 34); output.write('data', 36);
    output.writeUInt32LE(take.data.length * 2, 40);
    const gain = 24000 / take.peak;
    for (let i = 0; i < take.data.length; i++) {
        const envelope = Math.min(1, i / 32, (take.data.length - 1 - i) / 4600);
        output.writeInt16LE(Math.round(take.data[i] * gain * envelope), 44 + i * 2);
    }
    writeFileSync(path, output);
}

const credits = ['# Handpan recordings', '',
    'Source: [FreePats Hang tuned in D minor](https://freepats.zenvoid.org/ChromaticPercussion/hang.html), 2022-03-30, CC0 1.0.',
    'Performed by Mar; recorded by Gonzalo and Roberto. This app converts to mono, trims the lead-in, and levels the samples.',
    'Takes are ordered by measured attack level within each note. The original bank does not specify velocity layers.', '',
    '| Note | Light | Medium | Strong |', '| --- | --- | --- | --- |'];
for (const [index, note] of notes.entries()) {
    const takes = files.filter(file => file.startsWith(note + '_') && file.endsWith('.wav'))
        .map(prepare).sort((a, b) => a.strength - b.strength);
    if (takes.length < 3) throw new Error('Missing takes for ' + note);
    const selected = [takes[0], takes[Math.floor(takes.length / 2)], takes.at(-1)];
    selected.forEach((take, layer) => writeWav(take, new URL('hang' + index + '_' + layer + '.wav', raw)));
    credits.push('| ' + [note, ...selected.map(take => take.file)].join(' | ') + ' |');
}
writeFileSync(new URL('../app/src/main/assets/Handpan/Audio-Credits.md', import.meta.url), credits.join('\n') + '\n');
