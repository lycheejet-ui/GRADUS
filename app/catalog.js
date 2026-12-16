const rows = [
  ['Barbell Bench Press','杠铃卧推','胸部','杠铃','barbell bench press|卧推'],['Incline Barbell Bench Press','上斜杠铃卧推','胸部','杠铃','incline bench|上斜卧推'],['Dumbbell Bench Press','哑铃卧推','胸部','哑铃','db bench press|哑铃平板卧推'],['Incline Dumbbell Press','上斜哑铃卧推','胸部','哑铃','incline db press'],['Chest Press Machine','坐姿推胸','胸部','器械','machine chest press'],['Cable Fly','绳索夹胸','胸部','绳索','cable crossover'],['Push-Up','俯卧撑','胸部','自重','push up|俯卧撑'],
  ['Back Squat','杠铃深蹲','股四头肌','杠铃','barbell squat|深蹲'],['Front Squat','前蹲','股四头肌','杠铃','front squat'],['Leg Press','腿举','股四头肌','器械','leg press'],['Leg Extension','腿屈伸','股四头肌','器械','quad extension'],['Bulgarian Split Squat','保加利亚分腿蹲','股四头肌','哑铃','split squat'],['Goblet Squat','高脚杯深蹲','股四头肌','哑铃','goblet squat'],
  ['Romanian Deadlift','罗马尼亚硬拉','腘绳肌','杠铃','rdl|罗马尼亚硬拉'],['Lying Leg Curl','俯卧腿弯举','腘绳肌','器械','leg curl'],['Hip Thrust','臀推','臀部','杠铃','barbell hip thrust'],['Conventional Deadlift','传统硬拉','背部','杠铃','deadlift|硬拉'],['Glute Bridge','臀桥','臀部','自重','glute bridge'],
  ['Lat Pulldown','高位下拉','背部','绳索','pulldown|高位下拉'],['Pull-Up','引体向上','背部','自重','pull up|引体'],['Barbell Row','杠铃划船','背部','杠铃','bent over row|杠铃俯身划船'],['Seated Cable Row','坐姿绳索划船','背部','绳索','cable row'],['One-Arm Dumbbell Row','单臂哑铃划船','背部','哑铃','one arm row'],['Chest-Supported Row','胸托划船','背部','器械','chest supported row'],['Face Pull','面拉','肩部','绳索','face pull'],
  ['Overhead Press','站姿推举','肩部','杠铃','shoulder press|military press'],['Dumbbell Shoulder Press','哑铃肩推','肩部','哑铃','db shoulder press'],['Lateral Raise','侧平举','肩部','哑铃','side raise'],['Reverse Fly','反向飞鸟','肩部','哑铃','rear delt fly'],['Arnold Press','阿诺德推举','肩部','哑铃','arnold press'],
  ['Barbell Curl','杠铃弯举','二头肌','杠铃','biceps curl'],['Dumbbell Curl','哑铃弯举','二头肌','哑铃','db curl'],['Hammer Curl','锤式弯举','二头肌','哑铃','hammer curl'],['Triceps Pushdown','绳索下压','三头肌','绳索','cable pushdown'],['Overhead Triceps Extension','过顶臂屈伸','三头肌','哑铃','triceps extension'],['Close-Grip Bench Press','窄握卧推','三头肌','杠铃','close grip bench'],
  ['Plank','平板支撑','核心','自重','front plank'],['Cable Crunch','绳索卷腹','核心','绳索','kneeling crunch'],['Hanging Knee Raise','悬垂举膝','核心','自重','leg raise'],['Standing Calf Raise','站姿提踵','小腿','器械','calf raise'],['Seated Calf Raise','坐姿提踵','小腿','器械','seated calf raise'],
  ['Dumbbell Romanian Deadlift','哑铃罗马尼亚硬拉','腘绳肌','哑铃','dumbbell rdl'],['Machine Shoulder Press','器械肩推','肩部','器械','machine shoulder press'],['Smith Machine Squat','史密斯深蹲','股四头肌','史密斯机','smith squat'],['Cable Lateral Raise','绳索侧平举','肩部','绳索','cable lateral raise'],['Incline Dumbbell Curl','上斜哑铃弯举','二头肌','哑铃','incline curl'],['EZ-Bar Curl','EZ 杠弯举','二头肌','EZ 杠','ez curl'],
  ['Dumbbell Pullover','哑铃上拉','背部','哑铃','pullover'],['Pec Deck','蝴蝶机夹胸','胸部','器械','pec deck'],['Dips','双杠臂屈伸','胸部','自重','dip'],['Good Morning','早安式体前屈','腘绳肌','杠铃','good morning'],['Walking Lunge','行走弓步','股四头肌','哑铃','walking lunge'],['Step-Up','台阶踏步','股四头肌','哑铃','step up'],
];
export const EXERCISES = rows.map((r,i)=>({id:`ex-${i+1}`,name:r[0],nameZh:r[1],muscle:r[2],equipment:r[3],aliases:r[4].split('|'),source:'builtin',favorite:false}));
export const MUSCLES = [...new Set(EXERCISES.map(x=>x.muscle))];
export const EQUIPMENT = [...new Set(EXERCISES.map(x=>x.equipment))];
export function searchExercises(query='', filter='全部', custom=[]) {
 const all=[...EXERCISES,...custom]; const q=query.trim().toLocaleLowerCase();
 return all.filter(e=>(filter==='全部'||e.muscle===filter||e.equipment===filter)&&( !q || [e.name,e.nameZh,e.muscle,e.equipment,...(e.aliases||[])].some(v=>v.toLocaleLowerCase().includes(q))));
}
