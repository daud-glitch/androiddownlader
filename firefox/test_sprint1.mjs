import assert from "node:assert/strict";
import vm from "node:vm";
import { readFileSync } from "node:fs";
const source = name => readFileSync(new URL("./mobile/" + name, import.meta.url), "utf8");
const rulesCode = source("mobile-file-rules.js");
const captureCode = source("mobile-capture.js");
const ctx = vm.createContext({URL,encodeURIComponent});
vm.runInContext(rulesCode,ctx);
const rules=ctx.DDMobileFileRules;
for (const name of ["file.pdf","archive.ZIP","installer.EXE","image.png"]) {
  assert.equal(rules.isDirect("https://example.org/"+name+"?q=1"),true);
}
assert.equal(rules.isDirect("https://example.org/page"),false);
assert.equal(rules.isDirect("https://example.org/export?id=1",true),true);
for (const url of ["javascript:alert(1)","blob:https://example.org/x","file:///tmp/x","https://u:p@example.org/f.zip"]) {
  assert.equal(rules.valid(url),null);
  assert.equal(rules.appLink(url),null);
}
const signed="https://example.org/a%20b.zip?x=a%2Bb&y=2#part";
assert.equal(decodeURIComponent(rules.appLink(signed).split("url=")[1]),signed);

class Node {
  constructor(tag) {this.tagName=tag;this.children=[];this.attrs={};this.events={};this.style={};this.isConnected=true;}
  append(...nodes){this.children.push(...nodes)}
  setAttribute(k,v){this.attrs[k]=v}
  hasAttribute(k){return Object.hasOwn(this.attrs,k)}
  addEventListener(k,fn){this.events[k]=fn}
  attachShadow(){this.shadow=new Node("shadow");return this.shadow}
  remove(){this.isConnected=false;}
  focus(){}
  select(){}
}
function fixture(os, pref, ua) {
  const html=new Node("html");
  const handlers={};
  const location={assigned:[],assign(url){this.assigned.push(url)}};
  const shared=[];
  const win={};win.top=win;
  let change;
  const env={URL,encodeURIComponent,window:win,location,
    navigator:{userAgent:ua,share:async data=>shared.push(data.text)},
    document:{documentElement:html,createElement:t=>new Node(t),addEventListener:(k,fn)=>handlers[k]=fn},
    browser:{runtime:{getPlatformInfo:async()=>({os})},storage:{local:{get:async()=>({androidOfferFileLinks:pref})},onChanged:{addListener:fn=>change=fn}}}
  };
  const context=vm.createContext(env);
  vm.runInContext(rulesCode,context);
  return {context,handlers,html,location,shared,change:flag=>change({androidOfferFileLinks:{newValue:flag}},"local"),settings:changes=>change(changes,"local")};
}
function click(url, extras={}) {
  const anchor = new Node("a"); anchor.href=url;anchor.target="";anchor.clicks=0;
  anchor.click=()=>anchor.clicks++;
  const e={isTrusted:true,button:0,target:{closest:()=>anchor},defaultPrevented:false,
    preventDefault(){this.defaultPrevented=true},stopImmediatePropagation(){this.stopped=true},...extras};
  return {anchor,e};
}
const win=fixture("win",true,"Android");
await vm.runInContext(captureCode,win.context);
assert.equal(win.handlers.click,undefined,"No mobile click handler on Windows");
const off=fixture("android",false,"Desktop UA");
await vm.runInContext(captureCode,off.context);
const pdf=click("https://example.org/report.pdf");
off.handlers.click(pdf.e);
assert.equal(pdf.e.defaultPrevented,false,"Off by default");
off.change(true);
const page=click("https://example.org/page");
off.handlers.click(page.e);
assert.equal(page.e.defaultPrevented,false,"Ordinary navigation untouched");
const synthetic=click("https://example.org/report.pdf",{isTrusted:false});
off.handlers.click(synthetic.e);
assert.equal(synthetic.e.defaultPrevented,false,"Ignore generated events");
const file=click(signed);
off.handlers.click(file.e);
assert.equal(file.e.defaultPrevented,true);
const panel=off.html.children.at(-1);
const section=panel.shadow.children.find(el=>el.tagName==="section");
const open=section.children.find(el=>el.tagName==="a");
assert.equal(open.href,rules.appLink(signed));
const share=section.children.find(el=>el.textContent==="Share to DDownloader");
await share.events.click();
assert.deepEqual(off.shared,[signed]);
const proceed=section.children.find(el=>el.textContent==="Continue in Firefox");
proceed.events.click();
assert.equal(file.anchor.clicks,1,"Original anchor activated only on explicit browser choice");
assert.equal(panel.isConnected,false);
const next=click("https://example.org/software.exe");
off.handlers.click(next.e);
off.change(false);
assert.equal(off.html.children.at(-1).isConnected,false,"Disable removes pending prompt");
console.log("PASS: direct-file rules, signed URL preservation, unsafe URL rejection, Android platform gate, opt-in, normal navigation, prompt actions and original browser fallback");

assert.equal(rules.isDirect("https://example.org/file.exe",false,rules.parseFormats("pdf")),false);
assert.equal(rules.isDirect("https://example.org/file.exe",true,rules.parseFormats("pdf")),false);
assert.equal(rules.isDirect("https://example.org/file.custom",false,rules.parseFormats(".CUSTOM")),true);
assert.equal(rules.parseFormats("*.exe"),null);
const direct=fixture("android",true,"Android");
await vm.runInContext(captureCode,direct.context);
direct.settings({androidDirectOpen:{newValue:true},androidCaptureFormats:{newValue:"exe"}});
const allowed=click("https://example.org/setup.exe");
direct.handlers.click(allowed.e);
assert.equal(direct.location.assigned[0],rules.appLink("https://example.org/setup.exe",true));
assert.equal(allowed.e.defaultPrevented,true);
const rejected=click("https://example.org/report.pdf");
direct.handlers.click(rejected.e);
assert.equal(rejected.e.defaultPrevented,false);
assert.equal(direct.location.assigned.length,1);
console.log("PASS: opt-in direct opening, configurable formats, platform gating and browser fallback");
