export const uid = () => crypto.randomUUID();
export const localDate = (date=new Date()) => {const d=new Date(date);return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`};
export const fmtDate = (date) => new Intl.DateTimeFormat('zh-CN',{month:'short',day:'numeric'}).format(new Date(date));
export const num = value => {const n=Number(value);return Number.isFinite(n)&&n>=0?n:0};
export const validSet = s => Number.isFinite(Number(s.weight))&&Number(s.weight)>=0&&Number.isInteger(Number(s.reps))&&Number(s.reps)>0;
export const setVolume = s => validSet(s) ? Number(s.weight)*Number(s.reps) : 0;
export const workoutVolume = w => (w.exercises||[]).reduce((a,e)=>a+(e.sets||[]).filter(s=>s.done&&validSet(s)).reduce((b,s)=>b+setVolume(s),0),0);
export const completedSets = w => (w.exercises||[]).reduce((a,e)=>a+(e.sets||[]).filter(s=>s.done&&validSet(s)).length,0);
export const durationMinutes = w => Math.max(0,Math.round(((w.completedAt||Date.now())-w.startedAt)/60000));
export function estimateOneRepMax(weight,reps){const w=num(weight),r=Number(reps);return w>0&&r>0?Math.round(w*(1+r/30)*10)/10:0}
export function bestLift(workouts,exerciseId){let best=0;for(const w of workouts.filter(w=>w.status==='completed'))for(const e of w.exercises||[])if(e.exerciseId===exerciseId)for(const s of e.sets||[])if(s.done&&validSet(s))best=Math.max(best,estimateOneRepMax(s.weight,s.reps));return best}
export function computeStreak(workouts, now=new Date()){const dates=[...new Set(workouts.filter(w=>w.status==='completed').map(w=>w.completedDate||localDate(w.completedAt||w.startedAt)))].sort();if(!dates.length)return {current:0,best:0,lastDate:null};let best=1,run=1;for(let i=1;i<dates.length;i++){const gap=(Date.parse(`${dates[i]}T12:00:00Z`)-Date.parse(`${dates[i-1]}T12:00:00Z`))/86400000;if(gap<=3)run++;else run=1;best=Math.max(best,run)}const last=dates.at(-1);const gap=(Date.parse(`${localDate(now)}T12:00:00Z`)-Date.parse(`${last}T12:00:00Z`))/86400000;return {current:gap>=0&&gap<=2?run:0,best,lastDate:last}}
export function weeklyWorkoutCount(workouts, date=new Date()){const end=new Date(date);end.setHours(23,59,59,999);const start=new Date(end);start.setDate(start.getDate()-6);return workouts.filter(w=>w.status==='completed'&&new Date(w.completedAt)>=start&&new Date(w.completedAt)<=end).length}
export function personalRecords(workouts){const best=new Map();for(const w of workouts.filter(w=>w.status==='completed'))for(const e of w.exercises||[])for(const s of e.sets||[]){if(!s.done||!validSet(s))continue;const score=estimateOneRepMax(s.weight,s.reps);if(score<=0)continue;const old=best.get(e.exerciseId);if(!old||score>old.score)best.set(e.exerciseId,{exerciseId:e.exerciseId,score,weight:Number(s.weight),reps:Number(s.reps),date:w.completedDate||localDate(w.completedAt||w.startedAt),workoutId:w.id})}return [...best.values()]}
export function deriveAchievements(workouts){const done=workouts.filter(w=>w.status==='completed');const volume=done.reduce((a,w)=>a+workoutVolume(w),0);const streak=computeStreak(done);const prs=personalRecords(done);const completed=done.reduce((a,w)=>a+completedSets(w),0);return [
 {id:'first-workout',name:'第一步',description:'完成第一次训练',icon:'◈',progress:Math.min(done.length,1),target:1,unlocked:done.length>=1},
 {id:'ten-sessions',name:'稳定前行',description:'完成 10 次训练',icon:'↗',progress:Math.min(done.length,10),target:10,unlocked:done.length>=10},
 {id:'twenty-five-sessions',name:'积累成势',description:'完成 25 次训练',icon:'✳',progress:Math.min(done.length,25),target:25,unlocked:done.length>=25},
 {id:'first-pr',name:'突破基线',description:'建立一个动作个人最佳',icon:'↑',progress:Math.min(prs.length,1),target:1,unlocked:prs.length>0},
 {id:'ten-thousand',name:'万吨里程',description:'累计训练容量达到 10,000 kg',icon:'▥',progress:Math.min(Math.floor(volume),10000),target:10000,unlocked:volume>=10000},
 {id:'long-streak',name:'持续投入',description:'训练连续性达到 7 次',icon:'⌁',progress:Math.min(streak.best,7),target:7,unlocked:streak.best>=7},
 {id:'sets-100',name:'百组积累',description:'完成 100 个有效训练组',icon:'▤',progress:Math.min(completed,100),target:100,unlocked:completed>=100}
]}
export function xpSummary(workouts,transactions=[]){const entries=transactions.length?transactions:workouts.filter(w=>w.status==='completed').map(w=>({id:`completion-${w.id}`,amount:30,workoutId:w.id}));return entries.reduce((a,t)=>a+Number(t.amount||0),0)}
export function xpLevel(xp){const level=Math.floor(Math.sqrt(Math.max(0,xp)/100))+1;const floor=(level-1)**2*100,next=level**2*100;return {level,current:xp-floor,next:next-floor,progress:Math.max(0,Math.min(1,(xp-floor)/(next-floor))),floor,next}}
export function weeklyVolume(workouts,now=new Date()){const result=Array(7).fill(0);for(const w of workouts.filter(x=>x.status==='completed')){const d=new Date(w.completedAt||w.startedAt);const diff=Math.floor((Date.UTC(now.getFullYear(),now.getMonth(),now.getDate())-Date.UTC(d.getFullYear(),d.getMonth(),d.getDate()))/86400000);if(diff>=0&&diff<7)result[6-diff]+=workoutVolume(w)}return result}

export function workoutXPReward(transactions=[],now=new Date()){
  const instant=new Date(now),dayStart=new Date(instant);dayStart.setHours(0,0,0,0);
  const weekStart=new Date(dayStart);weekStart.setDate(weekStart.getDate()-((weekStart.getDay()+6)%7));
  const earnedSince=start=>transactions.filter(x=>{const at=Number(x.createdAt);return Number.isFinite(at)&&at>=start.getTime()&&at<=instant.getTime()}).reduce((sum,x)=>sum+Math.max(0,Number(x.amount)||0),0);
  return Math.max(0,Math.min(30,60-earnedSince(dayStart),300-earnedSince(weekStart)));
}
