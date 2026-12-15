import { PNG } from 'pngjs';
import { writeFile } from 'node:fs/promises';
// Raster icons without native build tools; large padding keeps the mark maskable.
for (const size of [180,192,512]) {
  const png = new PNG({width:size,height:size});
  const shapes = [
    [0,0,128,128,0,[112,85,235]],
    [35,28,58,51,8,[213,244,107]],
    [30,35,64,49,8,[223,248,243]],
    [24,47,80,53,13,[255,255,255]],
    [80,64,24,23,10,[213,244,107]],
    [87,71.5,8,8,4,[112,85,235]]
  ];
  for(let y=0;y<size;y++) for(let x=0;x<size;x++) {
    const px=(x+.5)*128/size,py=(y+.5)*128/size;
    let color=shapes[0][5];
    for(const [sx,sy,w,h,r,c] of shapes) {
      if(px<sx||px>sx+w||py<sy||py>sy+h) continue;
      const cx=Math.max(sx+r,Math.min(px,sx+w-r));
      const cy=Math.max(sy+r,Math.min(py,sy+h-r));
      if((px-cx)**2+(py-cy)**2<=r*r) color=c;
    }
    const i=(y*size+x)*4; png.data[i]=color[0];png.data[i+1]=color[1];png.data[i+2]=color[2];png.data[i+3]=255;
  }
  await writeFile(new URL(`../dist/icon-${size}.png`,import.meta.url),PNG.sync.write(png));
}
