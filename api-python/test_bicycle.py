
import requests
import base64
import json
import os

# Path from metadata
IMAGE_PATH = r"C:/Users/jonat/.gemini/antigravity/brain/01c5fb5a-74df-490e-b096-4b37bb925740/uploaded_image_1769062794554.png"
url = "http://127.0.0.1:5000/detect"

if not os.path.exists(IMAGE_PATH):
    print(f"Image not found at {IMAGE_PATH}")
    exit(1)

with open(IMAGE_PATH, "rb") as img_file:
    b64_string = base64.b64encode(img_file.read()).decode('utf-8')

# Send exactly what Java sends (target_class="Bicicleta", threshold=0.5)
payload = {
    "image_base64": b64_string,
    "target_class": "Bicicleta", 
    "threshold": 0.1
}

try:
    response = requests.post(url, json=payload)
    print(f"Status Code: {response.status_code}")
    print("Raw Response:")
    print(response.text)
except Exception as e:
    print(f"Error: {e}")
