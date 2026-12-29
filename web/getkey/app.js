(() => {
 const API=(window.NEBULA_API_BASE||"").replace(/\/$/,""); const $=id=>document.getElementById(id);
 async function call(path,body){const r=await fetch(API+path,{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify(body)});const d=await r.json().catch(()=>({}));if(!r.ok||d.success===false)throw new Error(d.message||"Không thể xác minh.");return d;}
 function msg(s,bad=false){$("status").textContent=s;$("status").style.color=bad?"#f19aa7":"#9aa4bb";}
 async function init(){ $("status").textContent="Mã GetKey được cấp bởi Admin. Nếu chưa có mã, hãy liên hệ người quản trị ứng dụng."; }

 $("claimForm").addEventListener("submit",async e=>{e.preventDefault();msg("Đang xác minh mã GetKey…");try{const d=await call("/getkey/claim",{username:$("username").value.trim(),claim_code:$("claimCode").value.trim()});$("token").textContent=d.token;$("result").classList.remove("hidden");msg(d.message);$("claimForm").classList.add("hidden");}catch(err){msg(err.message,true);}});
 $("copy").addEventListener("click",async()=>{try{await navigator.clipboard.writeText($("token").textContent);$("copy").textContent="Đã sao chép";}catch(e){msg("Hãy chọn và sao chép token thủ công.",true);}});
 $("download").addEventListener("click",()=>{
   const value=$("token").textContent.trim();
   if(!value){msg("Chưa có token để lưu.",true);return;}
   const blob=new Blob(["NEBULA AI TOKEN\n"+value+"\n"],{type:"text/plain;charset=utf-8"});
   const link=document.createElement("a");link.href=URL.createObjectURL(blob);link.download="nebula-token.txt";
   document.body.appendChild(link);link.click();link.remove();URL.revokeObjectURL(link.href);
 });
 init();
})();
