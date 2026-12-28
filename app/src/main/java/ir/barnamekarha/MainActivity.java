package ir.barnamekarha;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.telephony.*;
import android.provider.Settings;
import android.net.Uri;
import android.os.Build;
import java.util.*;
import java.io.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

public class MainActivity extends Activity {
  SQLiteDatabase db; LinearLayout root,list; int tab=0; String selectedDate; String pendingSmsPhone="";
  final String[] tabs={"روزانه","هفتگی","ماهانه"};
  final String[] states={"جدید","جاری","انجام‌شده"};
  final int[] stateColors={Color.rgb(235,243,255),Color.rgb(255,247,220),Color.rgb(220,244,225)};
  int green=Color.rgb(220,244,225), darkGreen=Color.rgb(25,112,54);

  public void onCreate(Bundle b){super.onCreate(b);db=openOrCreateDatabase("tasks.db",0,null);
    db.execSQL("CREATE TABLE IF NOT EXISTS tasks(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,kind TEXT NOT NULL,day TEXT NOT NULL)");
    db.execSQL("CREATE TABLE IF NOT EXISTS occurrences(task_id INTEGER NOT NULL,date TEXT NOT NULL,done INTEGER DEFAULT 0,PRIMARY KEY(task_id,date))");
    addColumn("tasks","status","TEXT DEFAULT 'جدید'"); addColumn("tasks","responsible","TEXT DEFAULT ''"); addColumn("tasks","phone","TEXT DEFAULT ''");
    addColumn("occurrences","warning","INTEGER DEFAULT 0");
    selectedDate=jalaliToday();render();
  }
  void addColumn(String table,String col,String def){try{db.execSQL("ALTER TABLE "+table+" ADD COLUMN "+col+" "+def);}catch(Exception ignored){}}
  String jalaliToday(){Calendar c=Calendar.getInstance();int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH));return String.format(Locale.US,"%04d/%02d/%02d",j[0],j[1],j[2]);}
  int[] gregorianToJalali(int gy,int gm,int gd){int[] gdm={0,31,59,90,120,151,181,212,243,273,304,334};int gy2=gm>2?gy+1:gy;int days=355666+365*gy+(gy2+3)/4-(gy2+99)/100+(gy2+399)/400+gd+gdm[gm-1];int jy=-1595+33*(days/12053);days%=12053;jy+=4*(days/1461);days%=1461;if(days>365){jy+=(days-1)/365;days=(days-1)%365;}int jm=days<186?1+days/31:7+(days-186)/30;int jd=1+(days<186?days%31:(days-186)%30);return new int[]{jy,jm,jd};}
  int[] jalaliToGregorian(int jy,int jm,int jd){jy+=1595;int days=-355668+365*jy+(jy/33)*8+((jy%33+3)/4)+jd;if(jm<7)days+=(jm-1)*31;else days+=186+(jm-7)*30;int gy=400*(days/146097);days%=146097;if(days>36524){gy+=100*((--days)/36524);days%=36524;if(days>=365)days++;}gy+=4*(days/1461);days%=1461;if(days>365){gy+=(days-1)/365;days=(days-1)%365;}int gd=days+1;int[] md={0,31,((gy%4==0&&gy%100!=0)||gy%400==0)?29:28,31,30,31,30,31,31,30,31,30,31};int gm=1;while(gm<=12&&gd>md[gm]){gd-=md[gm];gm++;}return new int[]{gy,gm,gd};}
  String[] parts(String d){return d.split("/");}
  String weekday(int y,int m,int d){int[] g=jalaliToGregorian(y,m,d);Calendar c=new GregorianCalendar(g[0],g[1]-1,g[2]);String[] w={"یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه","شنبه"};return w[c.get(Calendar.DAY_OF_WEEK)-1];}
  String weekdayNum(String date){String[] p=parts(date);return weekday(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));}
  String dayOfMonth(String date){return parts(date)[2];}
  String fa(String s){return s.replace('0','۰').replace('1','۱').replace('2','۲').replace('3','۳').replace('4','۴').replace('5','۵').replace('6','۶').replace('7','۷').replace('8','۸').replace('9','۹');}
  TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.rgb(35,45,55));t.setPadding(12,10,12,10);return t;}
  Button button(String s){Button b=new Button(this);b.setText(s);return b;}
  void render(){root=new LinearLayout(this);root.setOrientation(1);root.setPadding(12,8,12,8);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(Color.rgb(247,248,250));setContentView(root);
    TextView title=text("برنامه کارهای من",23);title.setGravity(Gravity.CENTER);root.addView(title);
    TextView date=text("تاریخ: "+fa(selectedDate)+"  |  "+weekdayNum(selectedDate),14);date.setGravity(Gravity.CENTER);root.addView(date);
    LinearLayout nav=new LinearLayout(this);for(int i=0;i<3;i++){final int x=i;Button b=button(tabs[i]);b.setOnClickListener(v->{tab=x;render();});nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));}root.addView(nav);
    LinearLayout actions=new LinearLayout(this);Button add=button("＋ افزودن کار");add.setOnClickListener(v->addTask());actions.addView(add,new LinearLayout.LayoutParams(0,-2,1));Button imp=button("فراخوانی اکسل");imp.setOnClickListener(v->pickExcel());actions.addView(imp,new LinearLayout.LayoutParams(0,-2,1));root.addView(actions);
    LinearLayout dates=new LinearLayout(this);Button prev=button("روز قبل");prev.setOnClickListener(v->{moveDate(-1);render();});Button next=button("روز بعد");next.setOnClickListener(v->{moveDate(1);render();});dates.addView(prev,new LinearLayout.LayoutParams(0,-2,1));dates.addView(next,new LinearLayout.LayoutParams(0,-2,1));root.addView(dates);
    ScrollView sc=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);sc.addView(list);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));showTasks();
  }
  void moveDate(int delta){String[] p=parts(selectedDate);int[] g=jalaliToGregorian(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));Calendar c=new GregorianCalendar(g[0],g[1]-1,g[2]);c.add(Calendar.DAY_OF_MONTH,delta);int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH));selectedDate=String.format(Locale.US,"%04d/%02d/%02d",j[0],j[1],j[2]);}
  void showTasks(){showSmsRecipients();String[] p=parts(selectedDate);int y=Integer.parseInt(p[0]),m=Integer.parseInt(p[1]);if(tab==0){header("کارهای روز "+fa(selectedDate));showForDate(selectedDate);}else if(tab==1){int[] g=jalaliToGregorian(y,m,Integer.parseInt(p[2]));Calendar c=new GregorianCalendar(g[0],g[1]-1,g[2]);while(c.get(Calendar.DAY_OF_WEEK)!=Calendar.SATURDAY)c.add(Calendar.DAY_OF_MONTH,-1);header("برنامه هفتگی");for(int i=0;i<7;i++){int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH));String d=String.format(Locale.US,"%04d/%02d/%02d",j[0],j[1],j[2]);header(weekdayNum(d)+" "+fa(d));showForDate(d);c.add(Calendar.DAY_OF_MONTH,1);}}else{header("برنامه ماهانه "+fa(p[0]+"/"+p[1]));int[] first=jalaliToGregorian(y,m,1);Calendar c=new GregorianCalendar(first[0],first[1]-1,first[2]);int days=0;while(true){int[] j=gregorianToJalali(c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH));if(j[0]!=y||j[1]!=m)break;days++;c.add(Calendar.DAY_OF_MONTH,1);}for(int n=1;n<=days;n++){String d=String.format(Locale.US,"%04d/%02d/%02d",y,m,n);header(weekdayNum(d)+" "+fa(d));showForDate(d);}}}
  void showForDate(String date){String wd=weekdayNum(date),md=dayOfMonth(date);String[] status={"جدید","جاری","انجام‌شده"};for(int s=0;s<3;s++){header(status[s]);Cursor c=db.rawQuery("SELECT id,title,responsible,phone FROM tasks WHERE status=? AND ((kind='D' AND day=?) OR (kind='W' AND day=?) OR (kind='M' AND day=?)) ORDER BY id",new String[]{status[s],date,wd,md});while(c.moveToNext())addTaskRow(c.getLong(0),c.getString(1),c.getString(2),c.getString(3),date);c.close();}}
  void addTaskRow(long id,String name,String responsible,String phone,String date){Cursor oc=db.rawQuery("SELECT done,warning FROM occurrences WHERE task_id=? AND date=?",new String[]{""+id,date});int done=0,warning=0;if(oc.moveToFirst()){done=oc.getInt(0);warning=oc.getInt(1);}oc.close();final int savedDone=done, savedWarning=warning;LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(6,4,6,4);card.setBackgroundColor(done==1?green:warning==1?Color.rgb(255,249,190):warning==2?Color.rgb(255,220,185):warning==3?Color.rgb(255,205,205):Color.WHITE);LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);CheckBox cb=new CheckBox(this);cb.setChecked(done==1);cb.setOnCheckedChangeListener((v,checked)->{db.execSQL("INSERT OR REPLACE INTO occurrences(task_id,date,done,warning) VALUES(?,?,?,?)",new Object[]{id,date,checked?1:0,savedWarning});render();});line.addView(cb);TextView t=text(name,16);line.addView(t,new LinearLayout.LayoutParams(0,-2,1));Button edit=button("ویرایش");edit.setOnClickListener(v->editTask(id));line.addView(edit);Button del=button("×");del.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("حذف کامل این کار؟").setPositiveButton("حذف",(a,b)->{db.delete("tasks","id=?",new String[]{""+id});db.delete("occurrences","task_id=?",new String[]{""+id});render();}).setNegativeButton("لغو",null).show());line.addView(del);card.addView(line);if(!responsible.isEmpty())card.addView(text("مسئول: "+responsible+(phone.isEmpty()?"":" — "+phone),12));LinearLayout opts=new LinearLayout(this);String[] warnings={"عادی","زرد: هشدار","نارنجی: نزدیک خطر","قرمز: متوقف"};Spinner sp=new Spinner(this);sp.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,warnings));sp.setSelection(warning);sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){boolean first=true;public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long l){if(first){first=false;return;}db.execSQL("INSERT OR REPLACE INTO occurrences(task_id,date,done,warning) VALUES(?,?,?,?)",new Object[]{id,date,savedDone,pos});render();}public void onNothingSelected(android.widget.AdapterView<?> a){}});opts.addView(text("هشدار:",13));opts.addView(sp);card.addView(opts);list.addView(card);}
  void header(String s){TextView h=text(s,17);h.setTextColor(Color.rgb(20,80,125));list.addView(h);}
  void addTask(){editTask(0);}
  void editTask(long id){EditText title=new EditText(this),person=new EditText(this),phone=new EditText(this);title.setHint("عنوان کار");person.setHint("مسئول");phone.setHint("شماره موبایل مسئول");phone.setInputType(3);Spinner kind=new Spinner(this),status=new Spinner(this);kind.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"روزانه","هفتگی","ماهانه"}));status.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,states));String oldKind="D",oldStatus="جدید",oldDay=selectedDate;if(id>0){Cursor c=db.rawQuery("SELECT title,kind,day,status,responsible,phone FROM tasks WHERE id=?",new String[]{""+id});if(c.moveToFirst()){title.setText(c.getString(0));oldKind=c.getString(1);oldDay=c.getString(2);oldStatus=c.getString(3);person.setText(c.getString(4));phone.setText(c.getString(5));}c.close();}kind.setSelection(oldKind.equals("W")?1:oldKind.equals("M")?2:0);status.setSelection(oldStatus.equals("جاری")?1:oldStatus.equals("انجام‌شده")?2:0);LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.addView(title);box.addView(text("دوره تکرار",13));box.addView(kind);box.addView(text("وضعیت",13));box.addView(status);box.addView(person);box.addView(phone);final String savedDay=oldDay;new AlertDialog.Builder(this).setTitle(id==0?"افزودن کار":"ویرایش کار").setView(box).setPositiveButton("ذخیره",(d,w)->{String n=title.getText().toString().trim();if(n.isEmpty())return;int k=kind.getSelectedItemPosition();String kd=k==0?"D":k==1?"W":"M";String day=k==0?selectedDate:k==1?weekdayNum(selectedDate):dayOfMonth(selectedDate);String st=states[status.getSelectedItemPosition()];if(id==0)db.execSQL("INSERT INTO tasks(title,kind,day,status,responsible,phone) VALUES(?,?,?,?,?,?)",new Object[]{n,kd,day,st,person.getText().toString().trim(),phone.getText().toString().trim()});else db.execSQL("UPDATE tasks SET title=?,kind=?,day=?,status=?,responsible=?,phone=? WHERE id=?",new Object[]{n,kd,day,st,person.getText().toString().trim(),phone.getText().toString().trim(),id});render();}).setNegativeButton("انصراف",null).show();}
  void pickExcel(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,77);}
  protected void onActivityResult(int r,int code,Intent data){super.onActivityResult(r,code,data);if(r==77&&code==RESULT_OK&&data!=null){try{InputStream in=getContentResolver().openInputStream(data.getData());Workbook wb=new XSSFWorkbook(in);int count=0;for(Sheet sh:wb)for(Row row:sh){if(row.getRowNum()==0)continue;String kind=cell(row,0).trim(),day=cell(row,1).trim(),name=cell(row,2).trim();if(name.isEmpty())continue;String k=kind.contains("روز")||kind.equalsIgnoreCase("D")?"D":kind.contains("هفت")||kind.equalsIgnoreCase("W")?"W":"M";if(k.equals("W"))day=normalizeWeek(day);if(k.equals("D"))day=day.replace('-','/');if(k.equals("M")){try{day=String.format(Locale.US,"%02d",Integer.parseInt(day.replaceAll("[^0-9]","")));}catch(Exception e){continue;}}if(!day.isEmpty()){db.execSQL("INSERT INTO tasks(title,kind,day,status) VALUES(?,?,?,'جدید')",new Object[]{name,k,day});count++;}}wb.close();in.close();new AlertDialog.Builder(this).setMessage(fa(""+count)+" کار وارد شد").setPositiveButton("باشه",null).show();render();}catch(Exception e){new AlertDialog.Builder(this).setMessage("خطا در خواندن اکسل؛ ستون‌ها باید نوع، روز، عنوان باشند.").setPositiveButton("باشه",null).show();}}}
  String cell(Row r,int n){Cell c=r.getCell(n);if(c==null)return "";if(c.getCellType()==CellType.NUMERIC)return String.valueOf((int)c.getNumericCellValue());return c.toString();}
  String normalizeWeek(String s){String[] days={"شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه"};for(String d:days)if(s.contains(d))return d;return s;}

  void showSmsRecipients(){
    header("ارسال پیامک جداگانه برای هر مسئول");
    Cursor c=db.rawQuery("SELECT responsible,phone,COUNT(*) FROM tasks WHERE status='جدید' AND phone IS NOT NULL AND TRIM(phone)<>'' GROUP BY phone,responsible ORDER BY responsible",null);
    boolean any=false;
    while(c.moveToNext()){
      any=true;
      String person=c.getString(0)==null?"بدون نام":c.getString(0).trim();
      String phone=c.getString(1)==null?"":c.getString(1).trim();
      int count=c.getInt(2);
      LinearLayout row=new LinearLayout(this);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(6,4,6,4);
      row.setBackgroundColor(Color.WHITE);
      TextView info=text(person+"\n"+phone+"  |  "+fa(String.valueOf(count))+" کار جدید",13);
      row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
      Button send=button("ارسال پیامک");
      send.setOnClickListener(v->confirmSendToPerson(phone,person));
      row.addView(send);
      list.addView(row);
    }
    c.close();
    if(!any) list.addView(text("مسئولی با کار جدید و شماره موبایل ثبت‌شده وجود ندارد.",13));
  }

  void confirmSendToPerson(String phone,String person){
    new AlertDialog.Builder(this)
      .setTitle("ارسال پیامک برای "+person)
      .setMessage("فقط کارهای جدید این مسئول به شماره "+phone+" ارسال شود؟")
      .setPositiveButton("ادامه",(d,w)->{
        pendingSmsPhone=phone;
        if(checkSelfPermission(android.Manifest.permission.SEND_SMS)!=android.content.pm.PackageManager.PERMISSION_GRANTED ||
           checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
          requestPermissions(new String[]{android.Manifest.permission.SEND_SMS,android.Manifest.permission.READ_PHONE_STATE},901);
        } else chooseSmsSubscriptionAndSend(phone);
      })
      .setNegativeButton("انصراف",null).show();
  }

  @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
    super.onRequestPermissionsResult(requestCode,permissions,grantResults);
    if(requestCode==901){
      boolean ok=true;
      for(int g:grantResults) if(g!=android.content.pm.PackageManager.PERMISSION_GRANTED) ok=false;
      if(ok) chooseSmsSubscriptionAndSend(pendingSmsPhone);
      else new AlertDialog.Builder(this)
        .setMessage("برای ارسال پیامک، مجوز پیامک و دسترسی به سیم‌کارت لازم است.")
        .setPositiveButton("باشه",null).show();
    }
  }

  void chooseSmsSubscriptionAndSend(String phone){
    try{
      SubscriptionManager sm=(SubscriptionManager)getSystemService(TELEPHONY_SUBSCRIPTION_SERVICE);
      List<SubscriptionInfo> sims=sm.getActiveSubscriptionInfoList();
      if(sims==null||sims.isEmpty()){
        new AlertDialog.Builder(this).setMessage("سیم‌کارت فعالی پیدا نشد.")
          .setPositiveButton("باشه",null).show();
        return;
      }
      String[] labels=new String[sims.size()];
      int selected=0;
      for(int i=0;i<sims.size();i++){
        SubscriptionInfo si=sims.get(i);
        String carrier=si.getCarrierName()==null?"سیم‌کارت":si.getCarrierName().toString();
        labels[i]=carrier+" — سیم‌کارت "+(si.getSimSlotIndex()+1);
        if(carrier.toLowerCase(Locale.ROOT).contains("irancell")||carrier.contains("ایرانسل")) selected=i;
      }
      final int[] choice={selected};
      new AlertDialog.Builder(this)
        .setTitle("انتخاب سیم‌کارت برای "+phone)
        .setSingleChoiceItems(labels,selected,(d,w)->choice[0]=w)
        .setPositiveButton("ارسال پیامک",(d,w)->{
          int subId=sims.get(choice[0]).getSubscriptionId();
          int count=SmsSender.sendTasksToPhone(this,subId,phone);
          String message=count>0
            ? "پیامک این مسئول برای ارسال به اپراتور تحویل داده شد."
            : count==0
              ? "برای این مسئول هیچ کار جدیدی برای ارسال پیدا نشد."
              : "ارسال پیامک انجام نشد. مجوزها، سیم‌کارت و آنتن‌دهی را بررسی کنید.";
          new AlertDialog.Builder(this).setMessage(message).setPositiveButton("باشه",(a,b)->render()).show();
        })
        .setNegativeButton("انصراف",null).show();
    }catch(SecurityException e){
      new AlertDialog.Builder(this).setMessage("دسترسی شناسایی سیم‌کارت داده نشده است.")
        .setPositiveButton("باشه",null).show();
    }
  }
}
