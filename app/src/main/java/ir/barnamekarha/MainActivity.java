package ir.barnamekarha;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import java.util.*;
import java.io.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

public class MainActivity extends Activity {
  SQLiteDatabase db; LinearLayout root, list; int tab=0; String selectedDate;
  final String[] tabs={"روزانه","هفتگی","ماهانه"};
  int green=Color.rgb(220,244,225), darkGreen=Color.rgb(25,112,54);
  public void onCreate(Bundle b){super.onCreate(b); db=openOrCreateDatabase("tasks.db",0,null);
    db.execSQL("CREATE TABLE IF NOT EXISTS tasks(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,kind TEXT NOT NULL,day TEXT NOT NULL)");
    db.execSQL("CREATE TABLE IF NOT EXISTS occurrences(task_id INTEGER NOT NULL,date TEXT NOT NULL,done INTEGER DEFAULT 0,PRIMARY KEY(task_id,date))");
    selectedDate=jalaliToday(); render();
  }
  String jalaliToday(){ Calendar c=Calendar.getInstance(); int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH)); return String.format(Locale.US,"%04d/%02d/%02d",j[0],j[1],j[2]); }
  int[] gregorianToJalali(int gy,int gm,int gd){
    int[] gdm={0,31,59,90,120,151,181,212,243,273,304,334};
    int gy2=(gm>2)?gy+1:gy; int days=355666+365*gy+(gy2+3)/4-(gy2+99)/100+(gy2+399)/400+gd+gdm[gm-1];
    int jy=-1595+33*(days/12053); days%=12053; jy+=4*(days/1461); days%=1461;
    if(days>365){jy+=(days-1)/365;days=(days-1)%365;}
    int jm=(days<186)?1+days/31:7+(days-186)/30; int jd=1+((days<186)?days%31:(days-186)%30);
    return new int[]{jy,jm,jd};
  }
  String[] parts(String d){return d.split("/");}
  String weekday(int y,int m,int d){
    int[] g=jalaliToGregorian(y,m,d); Calendar c=new GregorianCalendar(g[0],g[1]-1,g[2]);
    String[] w={"یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه","شنبه"}; return w[c.get(Calendar.DAY_OF_WEEK)-1];
  }
  int[] jalaliToGregorian(int jy,int jm,int jd){
    jy+=1595; int days=-355668+365*jy+(jy/33)*8+((jy%33+3)/4)+jd;
    if(jm<7) days+=(jm-1)*31; else days+=186+(jm-7)*30;
    int gy=400*(days/146097); days%=146097;
    if(days>36524){gy+=100*((--days)/36524);days%=36524;if(days>=365)days++;}
    gy+=4*(days/1461);days%=1461;if(days>365){gy+=(days-1)/365;days=(days-1)%365;}
    int gd=days+1; int[] md={0,31,((gy%4==0&&gy%100!=0)||gy%400==0)?29:28,31,30,31,30,31,31,30,31,30,31};
    int gm=1; while(gm<=12&&gd>md[gm]){gd-=md[gm];gm++;} return new int[]{gy,gm,gd};
  }
  String fa(String s){return s.replace('0','۰').replace('1','۱').replace('2','۲').replace('3','۳').replace('4','۴').replace('5','۵').replace('6','۶').replace('7','۷').replace('8','۸').replace('9','۹');}
  TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.rgb(35,45,55));t.setPadding(12,12,12,12);return t;}
  Button button(String s){Button b=new Button(this);b.setText(s);return b;}
  void render(){
    root=new LinearLayout(this);root.setOrientation(1);root.setPadding(14,12,14,8);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(Color.rgb(247,248,250));setContentView(root);
    TextView title=text("برنامه کارهای من",23);title.setGravity(Gravity.CENTER);root.addView(title);
    TextView date=text("امروز: "+fa(selectedDate)+"  |  "+weekday(Integer.parseInt(parts(selectedDate)[0]),Integer.parseInt(parts(selectedDate)[1]),Integer.parseInt(parts(selectedDate)[2])),14);date.setGravity(Gravity.CENTER);root.addView(date);
    LinearLayout nav=new LinearLayout(this); for(int i=0;i<3;i++){final int x=i;Button b=button(tabs[i]);b.setOnClickListener(v->{tab=x;render();});nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));} root.addView(nav);
    LinearLayout actions=new LinearLayout(this);Button add=button("＋ افزودن کار");add.setOnClickListener(v->addTask());actions.addView(add,new LinearLayout.LayoutParams(0,-2,1));Button imp=button("فراخوانی اکسل");imp.setOnClickListener(v->pickExcel());actions.addView(imp,new LinearLayout.LayoutParams(0,-2,1));root.addView(actions);
    if(tab==0){Button prev=button("روز قبل");prev.setOnClickListener(v->{moveDate(-1);render();});Button next=button("روز بعد");next.setOnClickListener(v->{moveDate(1);render();});LinearLayout r=new LinearLayout(this);r.addView(prev,new LinearLayout.LayoutParams(0,-2,1));r.addView(next,new LinearLayout.LayoutParams(0,-2,1));root.addView(r);}
    ScrollView sc=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);sc.addView(list);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1)); showTasks();
  }
  void moveDate(int delta){String[] p=parts(selectedDate);int[] g=jalaliToGregorian(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));Calendar c=new GregorianCalendar(g[0],g[1]-1,g[2]);c.add(Calendar.DAY_OF_MONTH,delta);int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH));selectedDate=String.format(Locale.US,"%04d/%02d/%02d",j[0],j[1],j[2]);}
  void showTasks(){
    String[] p=parts(selectedDate); int y=Integer.parseInt(p[0]),m=Integer.parseInt(p[1]),d=Integer.parseInt(p[2]);
    if(tab==0){header("کارهای "+weekdayNum(selectedDate)+" — "+fa(selectedDate));showForDate(selectedDate);}
    else if(tab==1){
      String[] g=jalaliToGregorian(y,m,d); Calendar c=new GregorianCalendar(g[0],g[1]-1,g[2]);
      while(c.get(Calendar.DAY_OF_WEEK)!=Calendar.SATURDAY)c.add(Calendar.DAY_OF_MONTH,-1);
      header("هفته منتهی به جمعه");
      for(int i=0;i<7;i++){int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH));String date=String.format(Locale.US,"%04d/%02d/%02d",j[0],j[1],j[2]);header(weekdayNum(date)+" "+fa(date));showForDate(date);c.add(Calendar.DAY_OF_MONTH,1);}
    } else {
      header("برنامه ماهانه — "+fa(p[0]+"/"+p[1]));
      int[] first=jalaliToGregorian(y,m,1); Calendar c=new GregorianCalendar(first[0],first[1]-1,first[2]);
      int days=0; while(true){int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH));if(j[0]!=y||j[1]!=m)break;days++;c.add(Calendar.DAY_OF_MONTH,1);}
      for(int n=1;n<=days;n++){String date=String.format(Locale.US,"%04d/%02d/%02d",y,m,n);header(weekdayNum(date)+" "+fa(date));showForDate(date);}
    }
  }
  void showForDate(String date){
    String wd=weekdayNum(date), md=dayOfMonth(date);
    Cursor c=db.rawQuery("SELECT id,title FROM tasks WHERE (kind='D' AND day=?) OR (kind='W' AND day=?) OR (kind='M' AND day=?) ORDER BY id",new String[]{date,wd,md});
    while(c.moveToNext()){
      long id=c.getLong(0);String name=c.getString(1);Cursor oc=db.rawQuery("SELECT done FROM occurrences WHERE task_id=? AND date=?",new String[]{String.valueOf(id),date});int done=oc.moveToFirst()?oc.getInt(0):0;oc.close();
      LinearLayout row=new LinearLayout(this);row.setPadding(6,4,6,4);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackgroundColor(done==1?green:Color.WHITE);
      CheckBox cb=new CheckBox(this);cb.setChecked(done==1);cb.setOnCheckedChangeListener((v,checked)->{db.execSQL("INSERT OR REPLACE INTO occurrences(task_id,date,done) VALUES(?,?,?)",new Object[]{id,date,checked?1:0});row.setBackgroundColor(checked?green:Color.WHITE);t.setTextColor(checked?darkGreen:Color.DKGRAY);});
      row.addView(cb);TextView t=text(name,16);t.setTextColor(done==1?darkGreen:Color.DKGRAY);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
      Button del=button("حذف");del.setOnClickListener(v->{new AlertDialog.Builder(this).setMessage("این کار از همه تاریخ‌های تکرارشونده حذف شود؟").setPositiveButton("حذف",(a,b)->{db.delete("tasks","id=?",new String[]{String.valueOf(id)});db.delete("occurrences","task_id=?",new String[]{String.valueOf(id)});render();}).setNegativeButton("انصراف",null).show();});row.addView(del);list.addView(row);
    }c.close();
  }
  void header(String s){TextView h=text(s,17);h.setTextColor(Color.rgb(20,80,125));list.addView(h);}
  String weekdayNum(String date){String[] p=parts(date);return weekday(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));}
  String dayOfMonth(String date){return parts(date)[2];}
  void query(String sql,String[] args){Cursor c=db.rawQuery(sql,args);while(c.moveToNext()){long id=c.getLong(0);String name=c.getString(1);int done=c.getInt(4);LinearLayout row=new LinearLayout(this);row.setPadding(6,4,6,4);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackgroundColor(done==1?green:Color.WHITE);
    CheckBox cb=new CheckBox(this);cb.setChecked(done==1);cb.setOnCheckedChangeListener((v,checked)->db.execSQL("UPDATE tasks SET done=? WHERE id=?",new Object[]{checked?1:0,id}));row.addView(cb);
    TextView t=text(name,16);t.setTextColor(done==1?darkGreen:Color.DKGRAY);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
    Button del=button("حذف");del.setOnClickListener(v->{db.delete("tasks","id=?",new String[]{String.valueOf(id)});render();});row.addView(del);list.addView(row);
  }c.close();}
  void addTask(){final EditText input=new EditText(this);input.setHint("عنوان کار");String[] opts={"روزانه","هفتگی","ماهانه"};final int[] chosen={tab};new AlertDialog.Builder(this).setTitle("افزودن کار").setView(input).setSingleChoiceItems(opts,tab,(d,w)->{chosen[0]=w;}).setPositiveButton("ثبت",(d,w)->{String s=input.getText().toString().trim();if(!s.isEmpty()){String kind=chosen[0]==0?"D":chosen[0]==1?"W":"M";String day=chosen[0]==0?selectedDate:chosen[0]==1?weekdayNum(selectedDate):dayOfMonth(selectedDate);db.execSQL("INSERT INTO tasks(title,kind,day) VALUES(?,?,?)",new Object[]{s,kind,day});render();}}).setNegativeButton("انصراف",null).show();}
  void pickExcel(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,77);}
  protected void onActivityResult(int r,int code,Intent data){super.onActivityResult(r,code,data);if(r==77&&code==RESULT_OK&&data!=null){try{InputStream in=getContentResolver().openInputStream(data.getData());Workbook wb=new XSSFWorkbook(in);int count=0;
    for(Sheet sh:wb){for(Row row:sh){if(row.getRowNum()==0)continue;String kind=cell(row,0).trim(),day=cell(row,1).trim(),title=cell(row,2).trim();if(title.isEmpty())continue;
      String k=kind.contains("روز")||kind.equalsIgnoreCase("D")?"D":kind.contains("هفت")||kind.equalsIgnoreCase("W")?"W":"M";
      if(k.equals("W")){day=normalizeWeek(day);} if(k.equals("D"))day=normalizeDate(day); if(k.equals("M"))day=String.format(Locale.US,"%02d",Integer.parseInt(day.replaceAll("[^0-9]","")));
      if(!day.isEmpty()){Cursor c=db.rawQuery("SELECT id FROM tasks WHERE kind=? AND day=? AND title=?",new String[]{k,day,title});boolean exists=c.moveToFirst();c.close();if(!exists){db.execSQL("INSERT INTO tasks(title,kind,day) VALUES(?,?,?)",new Object[]{title,k,day});count++;}}
    }}wb.close();in.close();new AlertDialog.Builder(this).setMessage(fa(""+count)+" کار وارد شد.").setPositiveButton("باشه",null).show();render();
    }catch(Exception e){new AlertDialog.Builder(this).setMessage("خواندن فایل ناموفق بود. قالب اکسل را بررسی کنید.").setPositiveButton("باشه",null).show();}}
  }
  String cell(Row r,int n){Cell c=r.getCell(n);if(c==null)return "";c.setCellType(CellType.STRING);return c.getStringCellValue();}
  String normalizeWeek(String s){String[] days={"شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه"};for(String d:days)if(s.contains(d))return d;return s;}
  String normalizeDate(String s){return s.replace('-','/').trim();}
}