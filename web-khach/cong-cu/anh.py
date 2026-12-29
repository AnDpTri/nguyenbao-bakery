"""Cắt ảnh bánh tiệm đã làm cho web khách: python web-khach/cong-cu/anh.py
Cắt để bỏ phần thừa, tên trẻ em (29) và danh thiếp của người khác (43). Không xoá hay che gì trên bánh."""
import os
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); SRC = os.path.join(HERE, '../../firebase/hosting/public/mau-banh'); OUT = os.path.join(HERE, '../public/anh')
MAN = os.path.join(HERE, '../../app/src/main/res/drawable-nodpi')
# số ảnh: (trái, trên, phải, dưới) theo phần của ảnh
CROP = {'19': (0, .16, 1, .95), '21': (.04, .3, .97, .9), '23': (.03, .16, 1, .98), '26': (0, .16, 1, 1), '27': (0, .12, 1, 1), '29': (.1, .26, .92, .82), '31': (.02, .1, .97, .79),
        '32': (0, .19, 1, .93), '35': (.03, .22, .97, .92), '36': (.03, .22, .97, .9), '37': (0, .1, 1, .84), '38': (0, .08, 1, .8), '39': (.08, .1, .96, .74), '41': (0, .02, 1, .76),
        '42': (.04, .14, .98, .84), '43': (0, .215, 1, .85), '44': (.06, .08, 1, .82)}
os.makedirs(OUT, exist_ok=True); total = 0
def put(im, name):
    global total
    for w in (360, 720):
        r = im if im.width <= w else im.resize((w, round(im.height * w / im.width)), Image.Resampling.LANCZOS)
        f = os.path.join(OUT, f'{name}-{w}.webp'); r.save(f, quality=78, method=6); total += os.path.getsize(f)
    print(f"  '{name}': [{im.width}, {im.height}],")
for n, (l, t, r, b) in CROP.items():
    im = Image.open(os.path.join(SRC, n + '.jpg')).convert('RGB'); w, h = im.size; put(im.crop((int(l * w), int(t * h), int(r * w), int(b * h))), n)
for n in ('pizza', 'burger', 'brioche', 'floss'):
    f = next(os.path.join(MAN, x) for x in os.listdir(MAN) if n in x and x.endswith(('.jpg', '.webp', '.png'))); im = Image.open(f).convert('RGB'); s = min(im.size); put(im.crop(((im.width - s) // 2, (im.height - s) // 2, (im.width + s) // 2, (im.height + s) // 2)), n)
print(total // 1024, 'KB')
