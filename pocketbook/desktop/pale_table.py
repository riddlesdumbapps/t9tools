"""Moves fake receipts from a dark table to a pale wooden one, nearly as bright as the paper."""
import cv2,glob,sys,numpy as np
N=np.random.default_rng(1)
for f in glob.glob(sys.argv[1]+'/*.jpg'):
    im=cv2.imread(f,0);_,m=cv2.threshold(cv2.GaussianBlur(im,(25,25),0),0,255,cv2.THRESH_OTSU);c=max(cv2.findContours(m,0,2)[0],key=cv2.contourArea);k=np.zeros_like(im);cv2.fillPoly(k,[cv2.convexHull(c)],255)
    p=np.median(im[k>0]);bg=np.full(im.shape,p*.86,np.float32)+cv2.GaussianBlur(N.normal(0,60,im.shape).astype(np.float32),(0,0),sigmaX=60,sigmaY=3)*3
    cv2.imwrite(f,np.where(k>0,im,bg.clip(0,255)).astype(np.uint8),[1,85])
