// Run the actual WebView script against a controlled DOM fixture with no external requests.
const fs=require('node:fs')
const vm=require('node:vm')
const assert=require('node:assert/strict')
const script=fs.readFileSync('patches/PlayerBar.kt','utf8').split('const val script="""')[1].split('"""')[0]
const video={tagName:'VIDEO',currentSrc:'https://example.org/a.webm',paused:false,ended:false,readyState:4,
    rect:{top:100,left:10,right:360,bottom:300},getBoundingClientRect(){return this.rect},
    querySelectorAll(){return [{src:'https://example.org/b.mp4'}]},style:{visibility:'visible',opacity:'1',display:'block'}}
const audio={...video,tagName:'AUDIO',currentSrc:'https://example.org/a.mp3',rect:{left:0,top:350,bottom:400,right:300},querySelectorAll(){return []}}
const view={width:390,height:700,offsetLeft:0,offsetTop:0}
const nodes=[video,audio]
const page={getComputedStyle:e=>e.style,window:{visualViewport:view},location:{hostname:'example.org'},document:{hidden:false,querySelectorAll:()=>nodes}}
const probe=()=>vm.runInNewContext(script,page,{timeout:1000})
assert.equal(probe().kind,'Video')
assert.equal(probe().urls.length,2)
assert.equal(probe().top,100/700)
view.offsetTop=80
assert.equal(probe().top,20/700)
video.paused=true
assert.equal(probe().kind,'Audio')
audio.paused=true
assert.equal(probe(),null)
video.paused=false
video.mediaKeys={}
assert.equal(probe(),null)
video.mediaKeys=null
video.controlsList={contains:v=>v==='nodownload'}
assert.equal(probe(),null)
video.controlsList=null
video.currentSrc='blob:https://example.org/1'
assert.equal(probe(),null)
page.location.hostname='m.youtube.com'
assert.equal(probe().urls.length,0)
page.location.hostname='youtube.com.example.org'
assert.equal(probe(),null)
video.currentSrc='https://example.org/a.mp4'
view.offsetTop=500
assert.equal(probe(),null)
view.offsetTop=0
video.style.visibility='hidden'
assert.equal(probe(),null)
video.style.visibility='visible'
page.document.hidden=true
assert.equal(probe(),null)
page.document.hidden=false
video.ended=true
assert.equal(probe(),null)
console.log('15 playback detection checks passed')
