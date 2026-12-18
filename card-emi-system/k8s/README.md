# Run on Kubernetes (minikube example)

```
minikube start
docker build -t card-emi-system:1.0 .          # from the folder that has the Dockerfile
minikube image load card-emi-system:1.0
kubectl apply -f k8s/
kubectl get pods -w                            # wait until emi-app is 1/1 Running
kubectl port-forward service/emi-app 8080:80   # then use http://localhost:8080
```
Useful: `kubectl logs deploy/emi-app`, `kubectl describe pod <name>`, `kubectl rollout status deploy/emi-app`,
`kubectl rollout undo deploy/emi-app`. Remove everything with `kubectl delete -f k8s/`.

Common problems: **CrashLoopBackOff** (read the logs: usually a wrong DB password or URL), **OOMKilled**
(raise the memory limit), **ImagePullBackOff** (image not loaded into the cluster).
