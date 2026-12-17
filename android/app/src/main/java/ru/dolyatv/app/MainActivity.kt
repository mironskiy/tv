package ru.dolyatv.app
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
class MainActivity:Activity(){
 private val lime=0xFFB7F34B.toInt();private val bg=0xFF080909.toInt();private val white=0xFFF4F6F1.toInt();private val muted=0xFF929991.toInt()
 private val fmt=NumberFormat.getNumberInstance(Locale("ru","RU"))
 private fun label(s:String,size:Float,color:Int=white,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)setTypeface(null,1);setPadding(0,7,0,7)}
 private fun action(s:String,fn:()->Unit)=Button(this).apply{text=s;setTextColor(bg);setBackgroundColor(lime);setOnClickListener{fn()}}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);show()}
 private fun show(){
  val root=LinearLayout(this).apply{orientation=1;setPadding(18,24,18,24);setBackgroundColor(bg)}
  root.addView(label("ДОЛЯ ТВ",13f,lime,true));root.addView(label("Продажи за "+SalesData.month(),16f,muted))
  val t=SalesData.totals(this);val total=t.sum();val share=if(total>0)t[2]/total*100 else 0.0
  root.addView(label(String.format(Locale.US,"%.1f%%",share),42f,lime,true));root.addView(label("Оборот: "+fmt.format(total)+" ₽",17f))
  SalesData.brands.forEachIndexed{i,b->root.addView(label(b+": "+fmt.format(t[i])+" ₽",15f))}
  root.addView(label("Быстро добавить продажу",18f,white,true))
  val amount=EditText(this).apply{hint="Сумма, ₽";inputType=8194;setTextColor(white);setHintTextColor(muted);setSingleLine(true)}
  root.addView(amount,LinearLayout.LayoutParams(-1,-2))
  SalesData.brands.forEachIndexed{i,b->root.addView(action("+ "+b){
   val v=amount.text.toString().replace(',','.').toDoubleOrNull()
   if(v==null||v<=0){amount.error="Введите сумму больше нуля"}else{SalesData.add(this,i,v);show()}
  },LinearLayout.LayoutParams(-1,-2).apply{topMargin=5})}
  root.addView(action("Импортировать копию из веб-таблицы"){importData()},LinearLayout.LayoutParams(-1,-2).apply{topMargin=16})
  root.addView(action("Экспортировать резервную копию"){exportData()},LinearLayout.LayoutParams(-1,-2).apply{topMargin=5})
  setContentView(ScrollView(this).apply{addView(root)})
 }
 private fun importData(){
  val input=EditText(this).apply{hint="Вставьте JSON из «Доля ТВ»";minLines=5;setTextColor(white)}
  AlertDialog.Builder(this).setTitle("Импорт данных").setView(input).setPositiveButton("Продолжить"){_,_->try{
   val data=JSONObject(input.text.toString());if(!SalesData.valid(data)||data.length()==0)throw Exception()
   AlertDialog.Builder(this).setMessage("Заменить текущие данные копией из веб-таблицы?").setNegativeButton("Отмена",null).setPositiveButton("Заменить"){_,_->SalesData.save(this,data);show()}.show()
  }catch(e:Exception){Toast.makeText(this,"Копия не распознана. Данные не изменены.",Toast.LENGTH_LONG).show()}}.setNegativeButton("Отмена",null).show()
 }
 private fun exportData(){
  val field=EditText(this).apply{setText(SalesData.load(this@MainActivity).toString());minLines=5;setTextIsSelectable(true);setTextColor(white)}
  AlertDialog.Builder(this).setTitle("Резервная копия JSON").setMessage("Скопируйте текст и сохраните его.").setView(field).setPositiveButton("Готово",null).show()
 }
}