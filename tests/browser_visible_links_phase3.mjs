import assert from "node:assert/strict";
import vm from "node:vm";
import { readFileSync, readdirSync } from "node:fs";
import path from "node:path";

function find(dir, target) {
  for (const entry of readdirSync(dir,{withFileTypes:true})) {
    const p=path.join(dir,entry.name);
    if (entry.isDirectory()) { const result=find(p,target);if(result)return result; }
    else if (entry.name===target)return p;
  }
}
const source=find("source","SmartLinks.kt");
assert.ok(source);
const code=readFileSync(source,"utf8");
const match=code.match(/view\.evaluateJavascript\("([^"\n]+)"\)/);
assert.ok(match,"WebView scanner source present");
function anchor(id,{visible=true,download=false,visibility="visible",display="block"}={}) {
    return { href:"https://example.org/"+id,hasAttribute:key=>key==="download"&&download,
        getClientRects:()=>visible?[{}]:[],visibility,display };
}
const anchors=[
  anchor("file.pdf"),anchor("export?id=1",{download:true}),anchor("hidden.pdf",{visible:false}),
  anchor("invisible.zip",{visibility:"hidden"}),anchor("collapsed.zip",{visibility:"collapse"}),
  anchor("none.zip",{display:"none"}),
  ...Array.from({length:600},(_,i)=>anchor("file"+i+".zip"))
];
let examined=0;
const result=vm.runInNewContext(match[1],{
  document:{querySelectorAll:s=>{assert.equal(s,"a[href]");return anchors;}},
  getComputedStyle:a=>{examined++;return {visibility:a.visibility,display:a.display};}
});
const files=JSON.parse(JSON.stringify(result));
assert.equal(examined,500);
assert.equal(files.length,496);
assert.deepEqual(files.slice(0,2),[
  {url:"https://example.org/file.pdf",download:false},
  {url:"https://example.org/export?id=1",download:true}
]);
assert.ok(!files.some(f=>/(hidden|invisible|collapsed|none)\./.test(f.url)));
console.log("PASS: live WebView scan script uses only visible ordinary anchors, explicit download flags and bounded input");
