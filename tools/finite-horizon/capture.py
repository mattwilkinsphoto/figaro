import sys,subprocess,datetime,json,platform
def utc():return datetime.datetime.now(datetime.timezone.utc).isoformat()
start=utc()
p=subprocess.run(sys.argv[2:],capture_output=True,text=True,errors='replace')
with open(sys.argv[1],'w',encoding='utf8')as f:json.dump(dict(start=start,end=utc(),cmd=sys.argv[2:],python=sys.version,platform=platform.platform(),exit=p.returncode,stdout=p.stdout,stderr=p.stderr),f)
print(p.stdout[-450:],p.stderr[-750:])
sys.exit(p.returncode)